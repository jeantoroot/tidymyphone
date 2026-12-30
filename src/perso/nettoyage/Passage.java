package perso.nettoyage;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.BatteryManager;
import android.util.Log;

/** Passage automatique : Android réveille l'appli environ une fois par heure quand le téléphone est au repos ; elle décide alors si c'est le moment. */
public class Passage extends JobService {
    private static final int TACHE = 1, DEMARRAGE = 2, RESULTAT = 3, RAPPEL = 5; private static final String CANAL = "problemes", BILANS = "bilans", VERSIONS = "versions", RAPPELS = "rappels";
    private volatile boolean arrete;

    static void programmer(Context c, Reglages r) {
        JobScheduler j = c.getSystemService(JobScheduler.class);
        if (!r.rappel()) { j.cancel(RAPPEL); c.getSystemService(NotificationManager.class).cancel(RAPPEL); }
        else if (j.getPendingJob(RAPPEL) == null) j.schedule(new JobInfo.Builder(RAPPEL, new ComponentName(c, Passage.class)).setPeriodic(3 * Rythme.HEURE).setPersisted(true).build());
        if (!r.auto()) { j.cancel(TACHE); c.getSystemService(NotificationManager.class).cancel(TACHE); return; }
        JobInfo n = new JobInfo.Builder(TACHE, new ComponentName(c, Passage.class)).setPeriodic(Rythme.HEURE).setRequiresCharging(r.enCharge()).setRequiresDeviceIdle(true).setPersisted(true).build(), v = j.getPendingJob(TACHE);
        if (v == null || v.isRequireCharging() != n.isRequireCharging() || v.getIntervalMillis() != n.getIntervalMillis()) j.schedule(n);
    }

    /** Après une mise à jour de l'appli, sans attendre qu'on l'ouvre. */
    public static class MiseAJour extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Reglages r = new Reglages(c); if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) { programmer(c, r); Maj.programmer(c, r); }
            // Avant Android 13, Shizuku ne sait pas repartir seul : le dire peu après le démarrage
            if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) && android.os.Build.VERSION.SDK_INT < 33 && r.auto() && android.os.SystemClock.elapsedRealtime() < 6 * 3_600_000)   // vrai démarrage : certains Samsung relancent aussi le système chaque nuit
                c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(DEMARRAGE, new ComponentName(c, Passage.class)).setMinimumLatency(3 * 60_000).setOverrideDeadline(15 * 60_000).build());
        }
    }

    @Override public boolean onStartJob(JobParameters p) {
        Reglages r = new Reglages(this);
        if (p.getJobId() == Maj.TACHE) {
            new Thread(() -> {
                try { Maj.Info v = Maj.chercher(this); if (v != null && r.option("maj") && !v.version().equals(r.majVue())) { notifier(this, VERSIONS, Maj.TACHE, "TidyMyPhone " + v.version() + " est disponible", "Touche pour voir les nouveautés et mettre à jour.", PendingIntent.getActivities(this, 4, new Intent[] {new Intent(this, Accueil.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), new Intent(this, Maj.class)}, PendingIntent.FLAG_IMMUTABLE)); r.majVue(v.version()); } }
                catch (java.io.IOException e) { Log.w("Nettoyage", "vérification de version", e); }
                jobFinished(p, false);
            }, "version").start();
            return true;
        }
        if (p.getJobId() == DEMARRAGE) {
            new Thread(() -> { if (Pont.attendre(this, 10) == Pont.Etat.ARRETE) { Intent i = getPackageManager().getLaunchIntentForPackage(Pont.SHIZUKU); notifier(this, CANAL, TACHE, "Shizuku s'est arrêté", "Touche, puis « Démarrer », pour garder le nettoyage automatique.", i == null ? null : PendingIntent.getActivity(this, 2, i, PendingIntent.FLAG_IMMUTABLE)); } jobFinished(p, false); }, "démarrage").start();
            return true;
        }
        if (p.getJobId() == RAPPEL) {
            long m = System.currentTimeMillis(); if (!Rythme.rappeler(r.rappel(), r.referenceRappel(), m, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))) return false;
            new Thread(() -> { rappeler(this); r.rappele(m); jobFinished(p, false); }, "rappel").start();
            return true;
        }
        if (!r.aFaire(System.currentTimeMillis())) return false;
        BatteryManager pile = getSystemService(BatteryManager.class); int niveau = pile.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        if (!Rythme.batterieSuffit(niveau, pile.isCharging(), r.batterie())) { r.report("Reporté : batterie à " + niveau + " %, le " + Ui.date(System.currentTimeMillis())); alerter(r); return false; }
        new Thread(() -> {
            try {
                Pont.Etat e = Pont.attendre(this, 30);
                if (e != Pont.Etat.PRET) throw new java.io.IOException(e == Pont.Etat.ARRETE ? "Shizuku est arrêté." : "Shizuku n'est pas autorisé.");
                Moteur.Analyse a = Moteur.analyser(this);
                if (!arrete) { Moteur.Bilan b = Moteur.nettoyer(this, a, a.automatiques(), true, true); Log.i("Nettoyage", "passage automatique : " + Calcul.taille(b.total())); if (r.option("notifier") && !b.interrompu) resultat(this, b); }
            } catch (Exception e) { Log.w("Nettoyage", "passage automatique impossible", e); r.report("Dernier essai sans succès, le " + Ui.date(System.currentTimeMillis()) + " : " + e.getMessage()); }
            alerter(r);
            jobFinished(p, false);      // sinon, nouvel essai une heure plus tard
        }, "passage").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { arrete = true; Pont.interrompre(); return false; }

    private void alerter(Reglages r) { long m = System.currentTimeMillis(); if (Rythme.prevenir(r.auto(), r.reference(), r.derniereAlerte(), m)) { prevenir(this); r.alerte(m); } }

    static void canal(Context c) {
        NotificationChannel n = new NotificationChannel(CANAL, "Nettoyage bloqué", NotificationManager.IMPORTANCE_LOW);
        n.setDescription("Si le nettoyage automatique ne peut pas se faire."); NotificationManager m = c.getSystemService(NotificationManager.class); m.createNotificationChannel(n);
        n = new NotificationChannel(BILANS, "Résultat du nettoyage automatique", NotificationManager.IMPORTANCE_LOW); n.setDescription("La place gagnée, après chaque passage."); m.createNotificationChannel(n);
        n = new NotificationChannel(RAPPELS, "Rappel de nettoyer", NotificationManager.IMPORTANCE_LOW); n.setDescription("Tous les quinze jours, si le nettoyage automatique est coupé."); m.createNotificationChannel(n);
        n = new NotificationChannel(VERSIONS, "Nouvelle version", NotificationManager.IMPORTANCE_LOW); n.setDescription("Quand une mise à jour de l'appli est disponible."); m.createNotificationChannel(n);
    }

    private static void resultat(Context c, Moteur.Bilan b) {
        PendingIntent i = PendingIntent.getActivities(c, 1, new Intent[] {new Intent(c, Accueil.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), new Intent(c, Detail.class).putExtra("date", b.date)}, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        java.util.List<String> l = new java.util.ArrayList<>(b.applis); if (b.restes > 0) l.add(Ui.nombre(b.restes, "reste d'appli supprimé", "restes d'applis supprimés")); if (b.aVoir > 0) l.add(Ui.nombre(b.aVoir, "reste d'appli à vérifier", "restes d'applis à vérifier") + " dans Déchets");
        notifier(c, BILANS, RESULTAT, b.total() > 0 ? Calcul.taille(b.total()) + " libérés" : "Tout est propre", l.isEmpty() ? "Le nettoyage de la semaine est fait." : String.join("\n", l), i);
    }

    /** Se passe de Shizuku : Android donne la place libre et, si la personne l'a permis, la taille des caches. */
    static void rappeler(Context c) {
        long caches = caches(c); String libre = Calcul.taille(android.os.Environment.getDataDirectory().getUsableSpace()) + " libres";
        notifier(c, RAPPELS, RAPPEL, caches < 0 ? "Un petit nettoyage ?" : "Un petit nettoyage ? " + Calcul.taille(caches) + " de caches", libre + ". Touche pour voir ce qui peut partir.", PendingIntent.getActivity(c, 5, new Intent(c, Accueil.class), PendingIntent.FLAG_IMMUTABLE));
    }
    /** Taille de tous les caches, ou -1 sans l'accès aux données d'utilisation. */
    static long caches(Context c) {
        try { return c.getSystemService(android.app.usage.StorageStatsManager.class).queryStatsForUser(android.os.storage.StorageManager.UUID_DEFAULT, android.os.Process.myUserHandle()).getCacheBytes(); }
        catch (java.io.IOException | RuntimeException e) { return -1; }
    }
    static boolean mesurePermise(Context c) { return c.getSystemService(android.app.AppOpsManager.class).unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.getPackageName()) == android.app.AppOpsManager.MODE_ALLOWED; }

    private static void prevenir(Context c) { notifier(c, CANAL, TACHE, "Le nettoyage n'a pas pu se faire", "Touche pour voir ce qui le bloque.", PendingIntent.getActivity(c, 0, new Intent(c, Accueil.class), PendingIntent.FLAG_IMMUTABLE)); }

    private static void notifier(Context c, String canal, int id, String titre, String texte, PendingIntent i) {
        canal(c); c.getSystemService(NotificationManager.class).notify(id, new Notification.Builder(c, canal).setSmallIcon(R.drawable.ic_notif).setColor(c.getColor(R.color.canard)).setContentTitle(titre).setContentText(texte.replace("\n", ", ")).setStyle(new Notification.BigTextStyle().bigText(texte)).setContentIntent(i).setAutoCancel(true).build());
    }
}
