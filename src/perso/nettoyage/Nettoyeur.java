package perso.nettoyage;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.IBinder;
import android.os.StatFs;
import android.util.Log;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Partie lancée par Shizuku, avec les droits d'ADB. Elle mesure, et n'efface que ce que l'ordre nomme, après avoir revérifié sur place.
 * Au moindre doute (liste des applis incomplète, chemin inattendu), elle s'abstient et le dit.
 */
public class Nettoyeur extends INettoyeur.Stub {
    private static final String TAG = "Nettoyage", APPELANT = "com.android.shell";
    private final Context contexte;
    private volatile boolean stop;

    public Nettoyeur() { this(null); }
    public Nettoyeur(Context c) { contexte = c; }     // appelé par Shizuku

    @Override public void destroy() { System.exit(0); }
    @Override public void interrompre() { stop = true; }

    /** Contrôle depuis un ordinateur, en lecture seule : CLASSPATH=<apk> app_process / perso.nettoyage.Nettoyeur */
    public static void main(String[] a) {
        Context c = null;
        try { android.os.Looper.prepareMainLooper(); Class<?> t = Class.forName("android.app.ActivityThread"); c = (Context) t.getMethod("getSystemContext").invoke(t.getMethod("systemMain").invoke(null)); } catch (Exception | LinkageError e) { System.err.println("sans contexte : " + e); }
        Nettoyeur n = new Nettoyeur(c); System.out.println(a.length > 0 && a[0].equals("doublons") ? n.doublons() : a.length > 0 && a[0].equals("usage") ? n.usage() : n.analyser()); System.exit(0);
    }

    // ---- Analyse ----

    @Override public synchronized String analyser() {
        JSONObject r = new JSONObject(); JSONArray erreurs = new JSONArray();
        try {
            r.put("erreurs", erreurs); r.put("libre", libre()); r.put("capacite", new StatFs(Environment.getDataDirectory().getPath()).getTotalBytes());
            try { r.put("caches", caches()); } catch (Exception e) { noter(erreurs, "mesure des caches", e); }
            try { r.put("restes", restes()); } catch (Exception e) { noter(erreurs, "recherche des restes", e); }
            try { r.put("installateurs", installateurs()); } catch (Exception e) { noter(erreurs, "recherche des installateurs", e); }
            try { r.put("vides", new JSONArray(Vides.chercher(partage(), System.currentTimeMillis()))); } catch (Exception e) { noter(erreurs, "recherche des dossiers vides", e); }
        } catch (Exception e) { throw new IllegalStateException(e.toString()); }
        return r.toString();
    }

    private JSONArray caches() throws Exception {
        Stats s = new Stats(); JSONArray l = new JSONArray(); int echecs = 0, lus = 0;
        Map<Integer, List<String>> parUid = new LinkedHashMap<>();
        for (int u : utilisateurs()) {
            Map<String, Integer> p;
            try { p = paquetsAvecUid(u); } catch (IOException e) { if (u == 0) throw e; Log.w(TAG, "utilisateur " + u + " illisible"); continue; }    // dossier sécurisé : fermé à ADB
            for (Map.Entry<String, Integer> e : p.entrySet()) parUid.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }
        for (Map.Entry<Integer, List<String>> e : parUid.entrySet()) {
            long c, q;
            try { c = s.cache(e.getKey()); q = s.quota(e.getKey()); lus++; } catch (Exception x) { if (echecs++ == 0) Log.w(TAG, "mesure " + e.getKey(), x); continue; }
            l.put(new JSONObject().put("uid", (int) e.getKey()).put("cache", c).put("quota", q).put("paquets", new JSONArray(e.getValue())));
        }
        if (lus == 0) throw new IOException("aucune appli mesurée");
        if (echecs > lus / 10) throw new IOException(echecs + " applis non mesurées");
        return l;
    }

    /** Taille d'une appli, et ce que contient la partie visible de son cache. Lecture seule. */
    @Override public synchronized String contenu(String paquet) {
        try {
            if (!Regles.nomDePaquet(paquet)) throw new IOException("nom inattendu");
            Integer uid = paquetsAvecUid(0).get(paquet); if (uid == null) throw new IOException("appli absente");
            android.app.usage.StorageStats t = new Stats().tout(uid); JSONObject r = new JSONObject().put("appli", t.getAppBytes()).put("donnees", t.getDataBytes()).put("cache", t.getCacheBytes()).put("externe", t.getExternalCacheBytes());
            List<JSONObject> l = new ArrayList<>(); File d = new File(partage(), "Android/data/" + paquet + "/cache"); File[] f = vraiDossier(d) ? d.listFiles() : null;
            if (f != null) for (File x : f) {
                if (Files.isSymbolicLink(x.toPath())) continue; long taille = x.length(); int n = 1;
                if (x.isDirectory()) { Mesure m = mesurer("", x.toPath()); taille = m.taille; n = m.fichiers; }
                if (n > 0) l.add(new JSONObject().put("nom", x.getName()).put("taille", taille).put("fichiers", n));
            }
            l.sort((x, y) -> Long.compare(y.optLong("taille"), x.optLong("taille"))); return r.put("elements", new JSONArray(l.subList(0, Math.min(8, l.size())))).toString();
        } catch (Exception e) { Log.w(TAG, "contenu", e); return "{}"; }
    }

    /** Sur demande : permet à Shizuku de rallumer le débogage sans fil, donc de repartir seul au démarrage (Android 13 et plus). */
    @Override public String relance() {
        try { return android.os.Build.VERSION.SDK_INT < 33 ? "non" : lancer(30, "pm", "grant", Pont.SHIZUKU, "android.permission.WRITE_SECURE_SETTINGS")[0]; } catch (Exception e) { Log.w(TAG, "relance", e); return "non"; }
    }

    /** Dernière ouverture de chaque appli, et applis dont un widget est en place. Lecture seule. */
    @Override public String usage() {
        try {
            JSONObject vues = new JSONObject(); JSONArray widgets = new JSONArray(); long m = System.currentTimeMillis();
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "usagestats"); Object s = Class.forName("android.app.usage.IUsageStatsManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
            Method q = Class.forName("android.app.usage.IUsageStatsManager").getMethod("queryUsageStats", int.class, long.class, long.class, String.class, int.class);
            for (int k = 0; k < 4; k++) {      // jours, semaines, mois, années
                Object r = q.invoke(s, k, m - 730 * Regles.JOUR, m, APPELANT, 0); if (r == null) continue;
                for (Object o : (List<?>) r.getClass().getMethod("getList").invoke(r)) { android.app.usage.UsageStats u = (android.app.usage.UsageStats) o; long t = Math.max(u.getLastTimeUsed(), Math.max(u.getLastTimeVisible(), u.getLastTimeForegroundServiceUsed())); if (t > vues.optLong(u.getPackageName())) vues.put(u.getPackageName(), t); }
            }
            if (vues.length() == 0) throw new IOException("Android n'a pas donné les dates d'ouverture.");      // sinon, tout paraîtrait oublié
            String d = exiger("dumpsys", "appwidget"); int i = d.indexOf("\nWidgets:"); if (i < 0) throw new IOException("Liste des widgets illisible."); int j = d.indexOf("\nHosts:", i);
            Matcher w = Pattern.compile("ComponentInfo\\{([^/}]+)/").matcher(d.substring(i, j < 0 ? d.length() : j)); while (w.find()) widgets.put(w.group(1));
            return new JSONObject().put("vues", vues).put("widgets", widgets).toString();
        } catch (Exception e) { throw new IllegalStateException(e.getMessage() == null ? e.toString() : e.getMessage()); }
    }

    @Override public String tailles(String uids) {
        try { JSONArray l = new JSONArray(uids); JSONObject r = new JSONObject(); Stats s = new Stats(); for (int i = 0; i < l.length(); i++) try { android.app.usage.StorageStats t = s.tout(l.getInt(i)); r.put("" + l.getInt(i), t.getAppBytes() + t.getDataBytes()); } catch (Exception e) { Log.w(TAG, "taille", e); } return r.toString(); } catch (Exception e) { throw new IllegalStateException(e.toString()); }
    }

    /** Sur appui seulement. Une appli ajoutée par la personne, jamais une appli d'usine. Renvoie "" si c'est fait, sinon l'explication. */
    @Override public synchronized String desinstaller(String paquet) {
        try { ajoutee(paquet); boolean archivee = !presente(paquet);
            // Android ne retire une appli archivée que pour tout le téléphone : seulement si aucun autre profil ne l'utilise
            if (archivee && exiger("dumpsys", "package", paquet).contains(" installed=true")) return "Un autre profil du téléphone utilise encore cette appli.";
            String[] s = archivee ? lancer(90, "pm", "uninstall", paquet) : lancer(90, "pm", "uninstall", "--user", "0", paquet); return paquets().contains(paquet) ? "Android a refusé : " + s[1] : ""; } catch (Exception e) { return "" + e.getMessage(); }
    }
    /** Demande au magasin d'origine de remettre une appli archivée. */
    @Override public String retablir(String paquet) {
        try { ajoutee(paquet); String[] s = lancer(60, "pm", "request-unarchive", "--user", "0", paquet); return "0".equals(s[0]) && s[1].contains("Success") ? "" : "Android a refusé : " + s[1]; } catch (Exception e) { return "" + e.getMessage(); }
    }
    private static boolean presente(String p) throws IOException { Set<String> r = new HashSet<>(); lire(r, exiger("pm", "list", "packages", "-3", "--user", "0")); return r.contains(p); }
    private static Set<String> paquets() throws IOException { Set<String> r = new HashSet<>(); lire(r, exiger("pm", "list", "packages", "-3", "-u", "--user", "0")); return r; }
    private static void ajoutee(String p) throws IOException { if (!Regles.nomDePaquet(p) || p.equals("io.github.jeantoroot.tidymyphone") || p.equals(Pont.SHIZUKU) || !paquets().contains(p)) throw new IOException("Cette appli ne peut pas être retirée d'ici."); }

    private static File partage() throws IOException {
        File f = new File("/storage/emulated/0");
        if (!new File(f, "Android/data").isDirectory()) throw new IOException("stockage pas encore déverrouillé");
        return f;
    }

    private JSONArray restes() throws Exception {
        File base = partage(); Set<String> connus = connus(); JSONArray l = new JSONArray();
        for (String racine : Regles.RACINES) {
            boolean haut = "stockage".equals(racine); File[] f = (haut ? base : new File(base, "Android/" + racine)).listFiles();
            if (f == null) { if ("data".equals(racine)) throw new IOException("dossier Android/data illisible"); continue; }
            for (File d : f) {
                if (!reste(racine, d.getName(), connus) || !vraiDossier(d)) continue;
                Mesure m = mesurer(racine, d.toPath()); if (haut && m.fichiers == 0) continue;      // déjà dans les dossiers vides
                l.put(new JSONObject().put("racine", racine).put("paquet", d.getName()).put("taille", m.taille).put("fichiers", m.fichiers).put("personnels", m.personnels)
                    .put("complet", m.complet).put("exemples", new JSONArray(m.exemples)));
            }
        }
        return l;
    }

    private static boolean reste(String racine, String nom, Set<String> connus) { return "stockage".equals(racine) ? Regles.resteRacine(nom, connus) : Regles.nomDePaquet(nom) && !connus.contains(nom); }

    /** Installateurs APK du dossier Téléchargements, chacun avec une suggestion. */
    private JSONArray installateurs() throws Exception {
        JSONArray l = new JSONArray(); if (contexte == null) return l; List<Conseil.Fichier> fiches = new ArrayList<>();
        File dl = new File(partage(), "Download"); List<File> apks = new ArrayList<>(); chercherApk(dl, 0, apks);
        PackageManager pm = contexte.getPackageManager();
        for (File f : apks) {
            try {
                PackageInfo i = pm.getPackageArchiveInfo(f.getPath(), 0); if (i == null) continue;
                Conseil.Fichier k = new Conseil.Fichier(i.packageName, i.getLongVersionCode()); k.installee = version(i.packageName);
                String m = Conseil.modifiee(i.packageName); if (m != null) k.morphe = version(m);
                if (parMorphe(i.packageName)) k.morphe = k.installee;                   // Reddit garde son nom une fois modifiée
                l.put(new JSONObject().put("chemin", f.getPath()).put("taille", f.length()).put("date", f.lastModified()).put("paquet", i.packageName).put("version", i.versionName).put("installee", k.installee != Conseil.ABSENTE).put("nom", nom(pm, i, f))); fiches.add(k);
            } catch (RuntimeException e) { Log.w(TAG, "installateur illisible", e); }
        }
        for (int i = 0; i < l.length(); i++) { Conseil.Avis a = Conseil.avis(fiches.get(i), fiches); l.getJSONObject(i).put("sens", a.sens).put("raison", a.raison); }
        return l;
    }

    private static String nom(PackageManager pm, PackageInfo i, File f) {
        try { i.applicationInfo.sourceDir = i.applicationInfo.publicSourceDir = f.getPath(); return pm.getApplicationLabel(i.applicationInfo).toString(); } catch (RuntimeException e) { return i.packageName; }
    }

    private boolean parMorphe(String paquet) {
        try { return "app.morphe.manager".equals(contexte.getPackageManager().getInstallSourceInfo(paquet).getInstallingPackageName()) && !paquet.startsWith("app.morphe."); } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private long version(String paquet) {
        try { return contexte.getPackageManager().getPackageInfo(paquet, 0).getLongVersionCode(); } catch (PackageManager.NameNotFoundException e) { return Conseil.ABSENTE; }
    }

    private static void chercherApk(File d, int niveau, List<File> l) {
        File[] f = d.listFiles(); if (f == null) return;
        for (File x : f) {
            if (Files.isSymbolicLink(x.toPath())) continue;
            if (x.isDirectory()) { if (niveau < 2) chercherApk(x, niveau + 1, l); } else if (x.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".apk") && l.size() < 200) l.add(x);
        }
    }

    // ---- Nettoyage ----

    /** Ordre : { liberer, surveilles:[uid], mesures:[uid], plancher, restes:[{racine,paquet,vide,sur}], installateurs:[{chemin,taille,date}], vides:[chemin] }. */
    @Override public synchronized String nettoyer(String texte) {
        stop = false; JSONObject r = new JSONObject(); JSONArray erreurs = new JSONArray();
        try {
            JSONObject o = new JSONObject(texte);
            r.put("erreurs", erreurs); r.put("libreAvant", libre());
            try { restesEffacer(o.optJSONArray("restes"), r, erreurs); } catch (Exception e) { noter(erreurs, "restes d'applis", e); }
            try { installateursEffacer(o.optJSONArray("installateurs"), r, erreurs); } catch (Exception e) { noter(erreurs, "installateurs", e); }
            try { videsEffacer(o.optJSONArray("vides"), r, erreurs); } catch (Exception e) { noter(erreurs, "dossiers vides", e); }
            long n = o.optLong("liberer"); r.put("cachesOk", true);
            if (n > 0 && !stop) try { cachesVider(n, o.optJSONArray("surveilles"), o.optJSONArray("mesures"), o.optDouble("plancher", 0), r); } catch (Exception e) { r.put("cachesOk", false); noter(erreurs, "vidage des caches", e); }
            r.put("libreApres", libre()); r.put("interrompu", stop);
        } catch (Exception e) { throw new IllegalStateException(e.toString()); }
        return r.toString();
    }

    /**
     * Par petites étapes. Certains caches ne se laissent pas vider, et Android descend alors plus bas que prévu chez les autres :
     * après chaque étape, on regarde jusqu'où il est descendu, et on s'arrête avant le niveau des applis ignorées.
     */
    private void cachesVider(long aLiberer, JSONArray uids, JSONArray mesures, double plancher, JSONObject r) throws Exception {
        Stats s = new Stats(); Map<Integer, Long> avant = new HashMap<>(), libres = new HashMap<>(), quotas = new HashMap<>();
        for (int i = 0; uids != null && i < uids.length(); i++) avant.put(uids.getInt(i), s.cache(uids.getInt(i)));
        for (int i = 0; mesures != null && i < mesures.length(); i++) { int u = mesures.getInt(i); if (!avant.containsKey(u)) { libres.put(u, s.cache(u)); quotas.put(u, Math.max(1, s.quota(u))); } }
        JSONArray entamees = new JSONArray(); double plusBas = Double.MAX_VALUE; int etapes = Calcul.etapes(aLiberer);
        for (int i = 1; i <= etapes && !stop && entamees.length() == 0; i++) {
            long part = aLiberer / etapes, debut = libre();
            String[] sortie = lancer(240, "pm", "trim-caches", Long.toString(debut + part), "internal");
            if (!"0".equals(sortie[0])) Log.i(TAG, "trim-caches : " + sortie[1]);
            for (Map.Entry<Integer, Long> e : avant.entrySet()) if (Calcul.entamee(e.getValue(), s.cache(e.getKey()))) entamees.put((int) e.getKey());
            if (libre() - debut < part / 20) break;           // Android n'a plus rien à donner
            double bas = Double.MAX_VALUE;
            for (Map.Entry<Integer, Long> e : libres.entrySet()) { long c = s.cache(e.getKey()); if (e.getValue() - c > Calcul.MO) bas = Math.min(bas, (double) c / quotas.get(e.getKey())); }
            Log.i(TAG, "étape " + i + "/" + etapes + " : niveau " + bas + ", plancher " + plancher);
            plusBas = Math.min(plusBas, bas); if (bas <= plancher) break;
        }
        r.put("entamees", entamees); JSONArray gains = new JSONArray(), refus = new JSONArray();
        for (Map.Entry<Integer, Long> e : libres.entrySet()) { long apres = s.cache(e.getKey()), g = e.getValue() - apres; refus.put(new JSONObject().put("uid", (int) e.getKey()).put("prouve", Calcul.prouve(e.getValue(), apres, quotas.get(e.getKey()), plusBas)).put("taille", Calcul.refus(e.getValue(), apres, quotas.get(e.getKey()), plusBas))); if (g > Calcul.MO) gains.put(new JSONObject().put("uid", (int) e.getKey()).put("taille", g).put("avant", e.getValue())); }
        r.put("gains", gains); r.put("refus", refus);
    }

    private void restesEffacer(JSONArray l, JSONObject r, JSONArray erreurs) throws Exception {
        long taille = 0; JSONArray faits = new JSONArray();
        if (l != null && l.length() > 0) {
            File base = partage(); Set<String> connus = connus();       // relu maintenant : l'appli a pu être réinstallée
            for (int i = 0; i < l.length() && !stop; i++) {
                String racine = l.getJSONObject(i).getString("racine"), paquet = l.getJSONObject(i).getString("paquet");
                File d = new File(base, Regles.dossier(racine, paquet));
                if (!Regles.RACINES.contains(racine) || !reste(racine, paquet, connus) || !vraiDossier(d)) { erreurs.put(paquet + " : laissé en place, la situation a changé"); continue; }
                Mesure m = mesurer(racine, d.toPath());
                if (l.getJSONObject(i).optBoolean("sur") && (m.personnels > 0 || !m.complet)) { erreurs.put(paquet + " : laissé en place, un fichier peut être personnel"); continue; }
                if (l.getJSONObject(i).optBoolean("vide") && (m.fichiers > 0 || !m.complet)) { erreurs.put(paquet + " : laissé en place, il n'est plus vide"); continue; }
                boolean ok = effacer(d.toPath());
                taille += ok ? m.taille : Math.max(0, m.taille - mesurer(racine, d.toPath()).taille);
                if (ok) faits.put(racine + "/" + paquet); else erreurs.put(paquet + " : effacé en partie");
            }
        }
        r.put("restesTaille", taille); r.put("restesFaits", faits);
    }

    private void installateursEffacer(JSONArray l, JSONObject r, JSONArray erreurs) throws Exception {
        long taille = 0; JSONArray faits = new JSONArray();
        for (int i = 0; l != null && i < l.length() && !stop; i++) {
            JSONObject o = l.getJSONObject(i); File f = new File(o.getString("chemin")); String racine = new File(partage(), "Download").getPath() + "/";
            boolean bon = f.getPath().startsWith(racine) && !f.getPath().contains("/../") && f.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".apk")
                && Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS) && f.length() == o.getLong("taille") && f.lastModified() == o.getLong("date");
            if (bon && f.delete()) { taille += o.getLong("taille"); faits.put(f.getName()); } else erreurs.put(f.getName() + " : laissé en place");
        }
        r.put("installateursTaille", taille); r.put("installateursFaits", faits);
    }

    @Override public synchronized String doublons() {
        stop = false;
        try {
            JSONArray l = new JSONArray();
            for (Copies.Groupe g : Copies.chercher(partage(), () -> stop)) { JSONArray k = new JSONArray(); for (Copies.Copie c : g.copies) k.put(new JSONObject().put("chemin", c.chemin).put("date", c.date)); l.put(new JSONObject().put("taille", g.taille).put("copies", k)); }
            return l.toString();
        } catch (Exception e) { throw new IllegalStateException(e.toString()); }
    }

    /** Ordre : { quand, groupes:[{ taille, garder:[chemin], enlever:[{chemin,date}] }] }. Renvoie ce qui est à la corbeille : [{ corbeille, origine, taille, date }]. */
    @Override public synchronized String ecarter(String ordre) {
        stop = false; JSONArray faits = new JSONArray();
        try {
            JSONObject o = new JSONObject(ordre); JSONArray l = o.getJSONArray("groupes"); long t = o.getLong("quand"); File base = partage();
            for (int i = 0; i < l.length() && !stop; i++) {
                JSONObject g = l.getJSONObject(i); List<String> gardes = new ArrayList<>(); JSONArray k = g.getJSONArray("garder"), e = g.getJSONArray("enlever"); for (int j = 0; j < k.length(); j++) gardes.add(k.getString(j));
                for (int j = 0; j < e.length(); j++) {
                    String c = e.getJSONObject(j).getString("chemin"), n = null; try { n = Copies.ecarter(base, c, g.getLong("taille"), e.getJSONObject(j).getLong("date"), gardes, t); } catch (IOException x) { Log.w(TAG, "doublon laissé", x); }
                    if (n != null) faits.put(new JSONObject().put("corbeille", n).put("origine", c).put("taille", g.getLong("taille")).put("date", t));
                }
            }
        } catch (Exception e) { if (faits.length() == 0) throw new IllegalStateException(e.toString()); Log.w(TAG, "doublons, arrêt en route", e); }
        return faits.toString();
    }

    /** Renvoie ce qui n'a pas pu être remis et se trouve encore à la corbeille. */
    @Override public synchronized String remettre(String ordre) {
        try {
            JSONArray l = new JSONArray(ordre), reste = new JSONArray(); File base = partage();
            for (int i = 0; i < l.length(); i++) { JSONObject o = l.getJSONObject(i); if (!Copies.remettre(base, o.getString("corbeille"), o.getString("origine")) && new File(base, o.getString("corbeille")).exists()) reste.put(o); }
            return reste.toString();
        } catch (Exception e) { throw new IllegalStateException(e.toString()); }
    }

    @Override public android.os.ParcelFileDescriptor ouvrir(String chemin) {
        try { File f = new File(partage(), chemin); return Copies.permis(chemin) && Files.isRegularFile(f.toPath(), LinkOption.NOFOLLOW_LINKS) ? android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY) : null; } catch (IOException e) { return null; }
    }

    private void videsEffacer(JSONArray l, JSONObject r, JSONArray erreurs) throws Exception {
        JSONArray faits = new JSONArray(); r.put("videsFaits", faits);
        for (int i = 0; l != null && i < l.length() && !stop; i++) if (Vides.effacer(partage(), l.getString(i))) faits.put(l.getString(i)); else erreurs.put(l.getString(i) + " : laissé en place, il n'est plus vide ou il est protégé");
    }

    // ---- Fichiers ----

    private static final class Mesure { long taille; int fichiers, personnels; boolean complet = true; final List<String> exemples = new ArrayList<>(); }      // exemples : les fichiers personnels d'abord

    private static boolean vraiDossier(File d) { return Files.isDirectory(d.toPath(), LinkOption.NOFOLLOW_LINKS); }

    private static Mesure mesurer(String racine, Path d) throws IOException {
        Mesure m = new Mesure();
        Files.walkFileTree(d, new SimpleFileVisitor<>() {       // ne suit jamais les liens
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                String n = d.relativize(f).toString(); m.fichiers++; m.taille += a.size();
                if (Regles.personnel(racine, n)) m.exemples.add(Math.min(m.personnels++, m.exemples.size()), n); else m.exemples.add(n);
                if (m.exemples.size() > 6) m.exemples.remove(6);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFileFailed(Path f, IOException e) { m.complet = false; return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult postVisitDirectory(Path x, IOException e) { if (e != null) m.complet = false; return FileVisitResult.CONTINUE; }
        });
        return m;
    }

    private static boolean effacer(Path d) throws IOException {
        boolean[] ok = {true};
        Files.walkFileTree(d, new SimpleFileVisitor<>() {
            private FileVisitResult un(Path f) { try { Files.delete(f); } catch (IOException e) { ok[0] = false; } return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) { return un(f); }
            @Override public FileVisitResult visitFileFailed(Path f, IOException e) { ok[0] = false; return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult postVisitDirectory(Path x, IOException e) { return un(x); }
        });
        return ok[0];
    }

    private static long libre() { return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes(); }

    // ---- Android ----

    private static final Pattern UTILISATEUR = Pattern.compile("UserInfo\\{(\\d+):"), LIGNE = Pattern.compile("^package:(\\S+)(?:\\s+uid:(\\d+))?");

    private static List<Integer> utilisateurs() throws IOException {
        List<Integer> l = new ArrayList<>(); Matcher m = UTILISATEUR.matcher(exiger("pm", "list", "users")); while (m.find()) l.add(Integer.parseInt(m.group(1)));
        if (!l.contains(0)) throw new IOException("utilisateurs du téléphone illisibles"); return l;
    }

    private static Map<String, Integer> paquetsAvecUid(int u) throws IOException {
        Map<String, Integer> r = new LinkedHashMap<>();
        for (String s : exiger("pm", "list", "packages", "-U", "--user", "" + u).split("\n")) { Matcher m = LIGNE.matcher(s.trim()); if (m.find() && m.group(2) != null) r.put(m.group(1), Integer.parseInt(m.group(2))); }
        return r;
    }

    /**
     * Tous les paquets connus d'Android, chez tous les utilisateurs (double messagerie, dossier sécurisé), y compris archivés ou retirés en gardant leurs données.
     * Exception : une appli d'usine retirée par tous reste dans la liste d'Android, mais ses dossiers sont bien des restes.
     */
    private static Set<String> connus() throws IOException {
        Set<String> r = new HashSet<>();
        for (int u : utilisateurs()) {
            int avant = r.size(), n = 0; String liste;
            // Les dossiers examinés sont ceux de l'utilisateur 0, dont la liste doit être complète ; les autres ajoutent une prudence
            try { liste = exiger("pm", "list", "packages", "-u", "--user", "" + u); } catch (IOException e) { if (u == 0) throw e; continue; }
            for (String s : liste.split("\n")) { Matcher m = LIGNE.matcher(s.trim()); if (m.find()) { r.add(m.group(1)); n++; } }
            if (u == 0 && n < 20) throw new IOException("liste des applis incomplète");
            Log.i(TAG, "utilisateur " + u + " : " + n + " paquets, " + (r.size() - avant) + " nouveaux");
        }
        Set<String> usine = new HashSet<>(), la = new HashSet<>(); boolean tous = true;
        for (int u : utilisateurs()) try { lire(la, exiger("pm", "list", "packages", "--user", "" + u)); if (u == 0) lire(usine, exiger("pm", "list", "packages", "-s", "-u", "--user", "0")); } catch (IOException e) { tous = false; }
        usine.removeAll(la); if (tous && la.size() >= 20) r.removeAll(usine);
        if (!r.contains("android") || !r.contains(APPELANT) || !r.contains("io.github.jeantoroot.tidymyphone")) throw new IOException("liste des applis incomplète");
        return r;
    }

    private static void lire(Set<String> r, String liste) { for (String s : liste.split("\n")) { Matcher m = LIGNE.matcher(s.trim()); if (m.find()) r.add(m.group(1)); } }

    private static String exiger(String... c) throws IOException { String[] s = lancer(30, c); if (!"0".equals(s[0])) throw new IOException(String.join(" ", c) + " : " + s[1]); return s[1]; }

    private static String[] lancer(int secondes, String... c) throws IOException {
        Process p = new ProcessBuilder(c).redirectErrorStream(true).start(); p.getOutputStream().close();
        StringBuilder b = new StringBuilder();
        Thread t = new Thread(() -> {
            try (BufferedReader l = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) { for (String s; (s = l.readLine()) != null; ) synchronized (b) { b.append(s).append('\n'); } } catch (IOException ignore) {}
        });
        t.start();
        try {
            if (!p.waitFor(secondes, TimeUnit.SECONDS)) { p.destroyForcibly(); throw new IOException("Android n'a pas répondu à temps"); }
            t.join(5000);
        } catch (InterruptedException e) { p.destroyForcibly(); throw new IOException("interrompu"); }
        synchronized (b) { return new String[] {"" + p.exitValue(), b.toString().trim()}; }
    }

    /** Service de statistiques d'Android, appelé au nom d'ADB : sa version publique refuserait un appelant sans appli. */
    private static final class Stats {
        private final Object service; private final Method stats, quota;
        Stats() throws Exception {
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "storagestats");
            Class<?> i = Class.forName("android.app.usage.IStorageStatsManager");
            service = Class.forName("android.app.usage.IStorageStatsManager$Stub").getMethod("asInterface", IBinder.class).invoke(null, b);
            stats = i.getMethod("queryStatsForUid", String.class, int.class, String.class); quota = i.getMethod("getCacheQuotaBytes", String.class, int.class, String.class);
        }
        android.app.usage.StorageStats tout(int uid) throws Exception { return (android.app.usage.StorageStats) stats.invoke(service, null, uid, APPELANT); }
        long cache(int uid) throws Exception { return tout(uid).getCacheBytes(); }
        long quota(int uid) throws Exception { return (Long) quota.invoke(service, null, uid, APPELANT); }
    }

    private static void noter(JSONArray l, String quoi, Exception e) {
        Throwable t = e instanceof java.lang.reflect.InvocationTargetException && e.getCause() != null ? e.getCause() : e;
        Log.w(TAG, quoi, t); l.put(quoi + " : " + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()));
    }
}
