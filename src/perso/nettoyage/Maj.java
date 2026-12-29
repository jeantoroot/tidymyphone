package perso.nettoyage;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Mises à jour : seul usage d'Internet. Lit la dernière version publiée sur GitHub, sans rien envoyer du téléphone. Android vérifie en plus la signature. */
public class Maj extends Activity {
    static final int TACHE = 4; static final String PAGE = "https://github.com/jeantoroot/tidymyphone";
    private static final String DERNIERE = "https://api.github.com/repos/jeantoroot/tidymyphone/releases/latest", FICHIERS = PAGE + "/releases/download/", SUITE = "nettoyage.SUITE";
    record Info(String version, String notes, String url, String empreinte, long taille) {}

    // ---- Vérification ----

    static void programmer(Context c, Reglages r) {
        JobScheduler j = c.getSystemService(JobScheduler.class); if (!r.option("maj")) { j.cancel(TACHE); return; }
        if (j.getPendingJob(TACHE) == null) j.schedule(new JobInfo.Builder(TACHE, new ComponentName(c, Passage.class)).setPeriodic(3 * Regles.JOUR).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
    }

    static String installee(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); } }

    /** La nouvelle version, ou null si l'appli est à jour. */
    static Info chercher(Context c) throws IOException {
        HttpURLConnection h = ouvrir(DERNIERE);
        try {
            if (h.getResponseCode() == 404) return null; if (h.getResponseCode() != 200) throw new IOException("GitHub a répondu " + h.getResponseCode() + ".");
            ByteArrayOutputStream o = new ByteArrayOutputStream(); try (InputStream i = h.getInputStream()) { copier(i, o, 1 << 20); }
            JSONObject r = new JSONObject(new String(o.toByteArray(), StandardCharsets.UTF_8)); String v = r.getString("tag_name"); if (!Version.plusRecente(v, installee(c))) return null; JSONArray l = r.getJSONArray("assets");
            for (int i = 0; i < l.length(); i++) {
                JSONObject f = l.getJSONObject(i); String u = f.getString("browser_download_url"), e = f.optString("digest");
                if (u.startsWith(FICHIERS) && u.endsWith(".apk") && e.startsWith("sha256:")) return new Info(v.replaceFirst("^v", ""), r.optString("body").trim(), u, e.substring(7), f.optLong("size"));
            }
            return null;
        } catch (JSONException e) { throw new IOException("Réponse de GitHub illisible.", e); } finally { h.disconnect(); }
    }

    private static HttpURLConnection ouvrir(String u) throws IOException { HttpURLConnection h = (HttpURLConnection) new URL(u).openConnection(); h.setConnectTimeout(15_000); h.setReadTimeout(30_000); h.setRequestProperty("User-Agent", "TidyMyPhone"); return h; }
    private static void copier(InputStream i, OutputStream o, long max) throws IOException { byte[] b = new byte[1 << 16]; long t = 0; for (int n; (n = i.read(b)) > 0; o.write(b, 0, n)) if ((t += n) > max) throw new IOException("Fichier trop gros."); }

    // ---- Installation ----

    private static File telecharger(Context c, Info v) throws IOException {
        File f = new File(c.getCacheDir(), "maj.apk"); HttpURLConnection h = ouvrir(v.url);
        try (InputStream i = h.getInputStream(); OutputStream o = new FileOutputStream(f)) { copier(i, o, 50 << 20); } finally { h.disconnect(); }
        try { StringBuilder s = new StringBuilder(); for (byte b : MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(f.toPath()))) s.append(String.format("%02x", b)); if (!s.toString().equalsIgnoreCase(v.empreinte)) throw new IOException("Le fichier reçu est abîmé."); } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
        return f;
    }

    private static void installer(Context c, File f) throws IOException {
        PackageInstaller p = c.getPackageManager().getPackageInstaller(); PackageInstaller.SessionParams q = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL); q.setAppPackageName(c.getPackageName()); q.setSize(f.length());
        try (PackageInstaller.Session s = p.openSession(p.createSession(q))) {
            try (InputStream i = new java.io.FileInputStream(f); OutputStream o = s.openWrite("appli", 0, f.length())) { copier(i, o, Long.MAX_VALUE); s.fsync(o); }
            s.commit(PendingIntent.getBroadcast(c, 4, new Intent(SUITE).setPackage(c.getPackageName()), PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
        }
    }

    // ---- Écran ----

    private Info trouvee; private TextView etat, notes; private Button bouton; private boolean occupe, autorise;
    private final BroadcastReceiver suite = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE); if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) { startActivity(i.getParcelableExtra(Intent.EXTRA_INTENT)); return; }
            fini(s == PackageInstaller.STATUS_SUCCESS ? "Mise à jour installée." : s == PackageInstaller.STATUS_FAILURE_ABORTED ? "Mise à jour annulée." : "Android a refusé la mise à jour : " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); LinearLayout l = Ui.page(this); l.addView(Ui.titre(this, "Mise à jour")); LinearLayout c = Ui.carte(this); int m = Ui.dp(this, 20); c.setPadding(m, m, m, m); l.addView(c);
        c.addView(etat = Ui.texte(this, "", 17, R.color.texte)); c.addView(notes = Ui.texte(this, "", 15, R.color.discret)); notes.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 16)); c.addView(bouton = Ui.bouton(this, "Mettre à jour", true, () -> { if (trouvee == null) verifier(); else mettre(); }));
        Ui.note(this, l, "Le téléchargement vient de la page publique de l'appli, sur GitHub. Android demande ton accord avant d'installer, et la première fois l'autorisation d'installer depuis TidyMyPhone. Tes réglages et ton historique sont gardés.");
        if (android.os.Build.VERSION.SDK_INT >= 33) registerReceiver(suite, new IntentFilter(SUITE), Context.RECEIVER_NOT_EXPORTED); else registerReceiver(suite, new IntentFilter(SUITE), "io.github.jeantoroot.tidymyphone.INTERNE", null);
        verifier();
    }
    @Override protected void onResume() { super.onResume(); if (autorise && trouvee != null && getPackageManager().canRequestPackageInstalls()) { autorise = false; mettre(); } }
    @Override protected void onDestroy() { unregisterReceiver(suite); super.onDestroy(); }

    private void fini(String s) { occupe = false; etat.setText(s); bouton.setEnabled(true); bouton.setText(trouvee == null ? "Vérifier à nouveau" : "Mettre à jour"); }
    private void travail(String s) { occupe = true; etat.setText(s); bouton.setEnabled(false); }

    private void verifier() {
        travail("Vérification…"); notes.setText(""); Context c = getApplicationContext();
        Ui.FOND.execute(() -> { Info i = null; String s; try { i = chercher(c); s = i == null ? "Tu as la dernière version, la " + installee(c) + "." : "La version " + i.version + " est disponible (" + Calcul.taille(i.taille) + ")."; } catch (IOException e) { s = "Vérification impossible. Es-tu connecté à Internet ?"; android.util.Log.w("Nettoyage", "mise à jour", e); }
            Info v = i; String t = s; Ui.ECRAN.post(() -> { if (!Ui.vivante(this)) return; trouvee = v; notes.setText(v == null ? "" : v.notes); fini(t); }); });
    }

    private void mettre() {
        if (occupe) return;
        // L'autorisation d'abord : la demander en pleine installation fait annuler celle-ci par Android
        if (!getPackageManager().canRequestPackageInstalls()) { autorise = true; etat.setText("Autorise TidyMyPhone à installer sa mise à jour, puis reviens ici."); startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + getPackageName()))); return; }
        travail("Téléchargement…"); Context c = getApplicationContext(); Info v = trouvee;
        Ui.FOND.execute(() -> { String s = null; try { File f = telecharger(c, v); try { installer(c, f); } finally { f.delete(); } } catch (IOException | RuntimeException e) { s = "La mise à jour n'a pas marché : " + e.getMessage(); android.util.Log.w("Nettoyage", "mise à jour", e); }
            String t = s; Ui.ECRAN.post(() -> { if (!Ui.vivante(this)) return; if (t != null) fini(t); else { etat.setText("Confirme dans la fenêtre d'Android."); bouton.setEnabled(true); occupe = false; } }); });
    }
}
