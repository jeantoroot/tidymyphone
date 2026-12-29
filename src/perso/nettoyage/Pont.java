package perso.nettoyage;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.IBinder;
import android.os.RemoteException;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import rikka.shizuku.Shizuku;

/** Liaison avec Shizuku : état, autorisation, appel de la partie qui a les droits d'ADB. */
final class Pont {
    private Pont() {}
    static final String SHIZUKU = "moe.shizuku.privileged.api";
    enum Etat { ABSENT, ARRETE, A_AUTORISER, REFUSE, PRET }

    private static volatile INettoyeur enCours;

    static Etat etat(Context c) {
        try { c.getPackageManager().getPackageInfo(SHIZUKU, 0); } catch (PackageManager.NameNotFoundException e) { return Etat.ABSENT; }
        try {
            if (!Shizuku.pingBinder()) return Etat.ARRETE;
            if (Shizuku.isPreV11()) return Etat.ABSENT;
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return Etat.PRET;
            return Shizuku.shouldShowRequestPermissionRationale() ? Etat.REFUSE : Etat.A_AUTORISER;
        } catch (RuntimeException e) { return Etat.ARRETE; }
    }

    /** Shizuku se signale peu après le démarrage de l'appli : lui laisser ce temps. */
    static Etat attendre(Context c, int secondes) {
        CountDownLatch l = new CountDownLatch(1); Shizuku.OnBinderReceivedListener o = l::countDown;
        Shizuku.addBinderReceivedListenerSticky(o);
        try { l.await(secondes, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } finally { Shizuku.removeBinderReceivedListener(o); }
        return etat(c);
    }

    interface Action<T> { T faire(INettoyeur n) throws RemoteException; }

    static String appeler(Context c, Action<String> a) throws IOException { return demander(c, a); }

    /** À appeler hors de l'écran. Lance la partie privilégiée, l'utilise, puis l'arrête. */
    static synchronized <T> T demander(Context c, Action<T> a) throws IOException {
        if (etat(c) != Etat.PRET) throw new IOException("Shizuku n'est pas disponible.");
        int version;
        try { version = (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (PackageManager.NameNotFoundException e) { throw new IOException(e); }
        Shizuku.UserServiceArgs args = new Shizuku.UserServiceArgs(new ComponentName(c.getPackageName(), Nettoyeur.class.getName())).daemon(false).processNameSuffix("nettoyeur").debuggable(false).version(version).tag("nettoyeur" + android.os.SystemClock.elapsedRealtime());      // un nom neuf à chaque fois : l'ancien peut être encore en train de s'arrêter
        CountDownLatch pret = new CountDownLatch(1); IBinder[] recu = new IBinder[1];
        ServiceConnection s = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName n, IBinder b) { recu[0] = b; pret.countDown(); }
            @Override public void onServiceDisconnected(ComponentName n) {}
        };
        try {
            Shizuku.bindUserService(args, s);
            if (!pret.await(30, TimeUnit.SECONDS) || recu[0] == null) throw new IOException("Shizuku n'a pas répondu.");
            INettoyeur n = INettoyeur.Stub.asInterface(recu[0]); enCours = n;
            return a.faire(n);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("Interrompu."); }
        catch (RemoteException e) { throw new IOException("Shizuku s'est arrêté pendant le travail.", e); }
        catch (RuntimeException e) { throw new IOException("Shizuku a refusé : " + e.getMessage(), e); }
        finally {
            enCours = null;
            try { Shizuku.unbindUserService(args, s, true); } catch (RuntimeException ignore) {}
        }
    }

    static void interrompre() { INettoyeur n = enCours; if (n != null) try { n.interrompre(); } catch (RemoteException ignore) {} }
}
