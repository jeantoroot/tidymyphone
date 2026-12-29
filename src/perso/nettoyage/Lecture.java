package perso.nettoyage;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Locale;

/** Prête un doublon affiché, en lecture seule, à l'appli choisie pour l'ouvrir. */
public class Lecture extends ContentProvider {
    static Uri adresse(String chemin) { return new Uri.Builder().scheme("content").authority("io.github.jeantoroot.tidymyphone.lecture").path(chemin).build(); }
    /** L'appli elle-même, pour la donner à un proche. */
    private static final String APPLI = "TidyMyPhone.apk";
    static Uri appli(android.content.Context c) { return adresse("/" + APPLI); }
    private static String chemin(Uri u) { String p = u.getPath(); return p == null ? "" : p.substring(1); }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { String n = chemin(u), t = MimeTypeMap.getSingleton().getMimeTypeFromExtension(n.substring(n.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)); return t == null ? "application/octet-stream" : t; }

    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        String c = chemin(u); if ("r".equals(mode) && c.endsWith(APPLI) && c.length() <= APPLI.length() + 1) return ParcelFileDescriptor.open(new java.io.File(getContext().getApplicationInfo().sourceDir), ParcelFileDescriptor.MODE_READ_ONLY);
        if (!"r".equals(mode) || !Doublons.affiche(c)) throw new FileNotFoundException(c);
        try { ParcelFileDescriptor p = Pont.demander(getContext(), n -> n.ouvrir(c)); if (p == null) throw new FileNotFoundException(c); return p; } catch (FileNotFoundException e) { throw e; } catch (IOException e) { throw new FileNotFoundException(e.getMessage()); }
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        String c = chemin(u); String[] k = p == null ? new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : p; MatrixCursor m = new MatrixCursor(k); Object[] v = new Object[k.length];
        for (int i = 0; i < k.length; i++) v[i] = OpenableColumns.DISPLAY_NAME.equals(k[i]) ? c.substring(c.lastIndexOf('/') + 1) : OpenableColumns.SIZE.equals(k[i]) ? (Object) (c.endsWith(APPLI) && c.length() <= APPLI.length() + 1 ? new java.io.File(getContext().getApplicationInfo().sourceDir).length() : Doublons.taille(c)) : null;
        m.addRow(v); return m;
    }
    /** État pour un contrôle depuis l'ordinateur : adb shell dumpsys activity provider io.github.jeantoroot.tidymyphone/perso.nettoyage.Lecture */
    @Override public void dump(java.io.FileDescriptor f, java.io.PrintWriter w, String[] a) {
        Reglages r = new Reglages(getContext()); w.println("auto=" + r.auto() + " dernier=" + r.dernier() + " garder=" + r.garder() + " jour=" + r.jour() + " heure=" + r.heure() + " batterie=" + r.batterie() + " enCharge=" + r.enCharge() + " prochain=" + Ui.date(r.prochain(System.currentTimeMillis())) + " report=" + r.report()); android.app.job.JobInfo t = getContext().getSystemService(android.app.job.JobScheduler.class).getPendingJob(1); w.println("tache=" + (t == null ? "aucune" : t.getIntervalMillis() / 60000 + " min, charge " + t.isRequireCharging())); w.println("rappel=" + r.rappel() + " prochain=" + Ui.date(r.referenceRappel() + Rythme.RAPPEL * Rythme.JOUR) + " caches=" + Passage.caches(getContext())); w.println("cumul=" + r.cumul()); org.json.JSONArray h = r.historique();
        for (int i = 0; i < h.length() && i < 10; i++) { org.json.JSONObject o = h.optJSONObject(i); w.println(Ui.date(o.optLong("date")) + " auto=" + o.optBoolean("auto") + " caches=" + o.optLong("caches") + " dechets=" + o.optLong("dechets") + " doublons=" + o.optLong("doublons") + " reussi=" + o.optBoolean("reussi", true) + " " + o.optJSONArray("remarques")); }
    }

    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
