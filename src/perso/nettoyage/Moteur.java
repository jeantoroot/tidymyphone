package perso.nettoyage;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Une analyse, puis un nettoyage, de la même façon à la main et la nuit. À appeler hors de l'écran. */
final class Moteur {
    private Moteur() {}

    static final String GARDE = "gardé à ta demande";
    static final class Dechet {
        boolean installateur, installee, vide; String nom; String racine, paquet, chemin, version, doute, raison = ""; int sens = Conseil.VOIR; long taille, date; int fichiers; List<String> exemples = new ArrayList<>();
        boolean choisi;
        boolean reste() { return !installateur && !vide; }
        String cle() { return installateur || vide ? chemin : racine + "/" + paquet; }
    }

    static final class Analyse {
        final long date = System.currentTimeMillis(); long libre, capacite; boolean cachesLus;
        List<Calcul.Cache> caches = new ArrayList<>(); List<Dechet> dechets = new ArrayList<>(); List<String> erreurs = new ArrayList<>();
        Calcul.Plan plan(Reglages r) { return Calcul.plan(caches, r::ignoree, r.garder()); }
        List<Dechet> choisis() { List<Dechet> l = new ArrayList<>(); for (Dechet d : dechets) if (d.choisi) l.add(d); return l; }
        /** Ce qu'on est sûr de libérer : déchets choisis et caches déjà vus se vider. */
        long sur(Reglages r, Calcul.Plan p) { return Calcul.sur(Calcul.parts(caches, r::ignoree, p)) + tailleChoisie(); }
        /** Ce qui part sans rien demander : les restes d'applis désinstallées où rien ne semble personnel. */
        List<Dechet> automatiques() { List<Dechet> l = new ArrayList<>(); for (Dechet d : dechets) if (d.reste() && d.doute == null) l.add(d); return l; }
        /** Restes d'applis où il faut un avis. */
        int aVoir() { int n = 0; for (Dechet d : dechets) if (d.reste() && d.doute != null && !d.doute.equals(GARDE)) n++; return n; }
        long tailleChoisie() { long t = 0; for (Dechet d : dechets) if (d.choisi) t += d.taille; return t; }
        List<String> cachesDe(int uid) { for (Calcul.Cache c : caches) if (c.uid == uid) return c.paquets; return List.of(); }
    }

    static final class Bilan { int restes, aVoir; long caches, dechets, date; boolean interrompu; List<String> applis = new ArrayList<>(); List<String> remarques = new ArrayList<>(); long total() { return caches + dechets; } }

    static Analyse analyser(Context c) throws IOException {
        Reglages reg = new Reglages(c);
        try {
            JSONObject o = new JSONObject(Pont.appeler(c, INettoyeur::analyser)); Analyse a = new Analyse();
            a.libre = o.optLong("libre"); a.capacite = o.optLong("capacite"); textes(o.optJSONArray("erreurs"), a.erreurs);
            JSONArray l = o.optJSONArray("caches"); a.cachesLus = l != null;
            for (int i = 0; l != null && i < l.length(); i++) {
                JSONObject x = l.getJSONObject(i); Calcul.Cache k = new Calcul.Cache(x.getInt("uid"), x.getLong("cache"), x.getLong("quota")); textes(x.getJSONArray("paquets"), k.paquets); a.caches.add(k);
            }
            reg.appliquerRefus(a.caches, a.date); reg.appliquerPreuves(a.caches);
            l = o.optJSONArray("restes");
            for (int i = 0; l != null && i < l.length(); i++) {
                JSONObject x = l.getJSONObject(i); Dechet d = new Dechet(); d.racine = x.getString("racine"); d.paquet = x.getString("paquet"); d.taille = x.getLong("taille"); d.fichiers = x.getInt("fichiers");
                textes(x.optJSONArray("exemples"), d.exemples); a.dechets.add(d);
            }
            for (int i = 0; l != null && i < l.length(); i++) {
                Dechet d = a.dechets.get(i); JSONObject x = l.getJSONObject(i);
                d.doute = reg.gardes().contains(d.cle()) ? GARDE : reg.ignorees().contains(d.paquet) ? "ignorée à la main" : Regles.doute(d.paquet, d.fichiers, x.getInt("personnels"), x.getBoolean("complet"));
                d.choisi = d.doute == null;
            }
            l = o.optJSONArray("installateurs");
            for (int i = 0; l != null && i < l.length(); i++) {
                JSONObject x = l.getJSONObject(i); Dechet d = new Dechet(); d.installateur = true; d.chemin = x.getString("chemin"); d.paquet = x.getString("paquet"); d.version = x.optString("version"); d.installee = x.optBoolean("installee"); d.nom = x.optString("nom", d.paquet);
                d.taille = x.getLong("taille"); d.date = x.getLong("date"); d.doute = "à choisir à la main"; d.sens = x.optInt("sens", Conseil.VOIR); d.raison = x.optString("raison"); a.dechets.add(d);
            }
            l = o.optJSONArray("vides");
            for (int i = 0; l != null && i < l.length(); i++) { Dechet d = new Dechet(); d.vide = true; d.chemin = l.getString(i); d.doute = "à choisir à la main"; a.dechets.add(d); }
            return a;
        } catch (JSONException e) { throw new IOException("Réponse illisible.", e); }
    }

    /** Efface ce qui est choisi dans l'analyse et, si « caches », les vide jusqu'au niveau prévu. Seul un vidage des caches compte comme nettoyage fait. */
    static Bilan nettoyer(Context c, Analyse a, Collection<Dechet> choisis, boolean automatique, boolean caches) throws IOException {
        if (automatique) choisis = a.automatiques();
        long debut = System.currentTimeMillis(); Reglages reg = new Reglages(c); Calcul.Plan plan = a.plan(reg);
        try {
            JSONArray restes = new JSONArray(), apks = new JSONArray(), vides = new JSONArray();
            for (Dechet d : choisis)
                if (d.vide) vides.put(d.chemin);
                else if (d.installateur) apks.put(new JSONObject().put("chemin", d.chemin).put("taille", d.taille).put("date", d.date));
                else restes.put(new JSONObject().put("racine", d.racine).put("paquet", d.paquet).put("vide", d.fichiers == 0).put("sur", d.doute == null));
            String ordre = new JSONObject().put("liberer", caches ? plan.liberer : 0).put("surveilles", new JSONArray(plan.surveilles)).put("mesures", new JSONArray(plan.mesures)).put("plancher", plan.plancher).put("restes", restes).put("installateurs", apks).put("vides", vides).toString();
            JSONObject o = new JSONObject(Pont.appeler(c, n -> n.nettoyer(ordre)));
            Bilan b = new Bilan(); b.dechets = o.optLong("restesTaille") + o.optLong("installateursTaille"); b.interrompu = o.optBoolean("interrompu");
            b.caches = !caches ? 0 : Math.max(0, o.optLong("libreApres") - o.optLong("libreAvant") - b.dechets);
            textes(o.optJSONArray("erreurs"), b.remarques);
            JSONArray e = o.optJSONArray("entamees");
            if (e != null && e.length() > 0) { Set<String> n = new HashSet<>(); for (int i = 0; i < e.length(); i++) for (String p : a.cachesDe(e.getInt(i))) { n.add(nom(c, p)); break; } b.remarques.add("Arrêt par prudence : le cache d'une appli ignorée a baissé (" + String.join(", ", n) + ")."); }
            if (b.interrompu) b.remarques.add("Passage interrompu avant la fin.");
            boolean reussi = caches && !b.interrompu && a.cachesLus && o.optBoolean("cachesOk");
            JSONArray effaces = new JSONArray(); Set<String> faits = new HashSet<>(); for (String k : new String[] {"restesFaits", "installateursFaits", "videsFaits"}) { JSONArray f = o.optJSONArray(k); for (int i = 0; f != null && i < f.length(); i++) faits.add(f.optString(i)); }
            for (Dechet d : choisis) { String k = d.installateur ? new java.io.File(d.chemin).getName() : d.cle(); if (faits.contains(k) && effaces.length() < 200) effaces.put(new JSONObject().put("nom", d.installateur ? k : d.vide ? d.chemin : d.paquet).put("quoi", d.installateur ? "Installateur" : d.vide || d.fichiers == 0 ? "Dossier vide" : "Reste d'appli").put("taille", d.taille)); }
            List<JSONObject> gains = new ArrayList<>(); JSONArray g = o.optJSONArray("gains"), applis = new JSONArray(); for (int i = 0; g != null && i < g.length(); i++) gains.add(g.getJSONObject(i));
            gains.sort((x, y) -> Long.compare(y.optLong("taille"), x.optLong("taille")));
            for (JSONObject x : gains) { List<String> p = a.cachesDe(x.optInt("uid")); if (!p.isEmpty() && applis.length() < 25) applis.put(new JSONObject().put("paquet", p.get(0)).put("avant", x.optLong("avant")).put("nom", nom(c, p.get(0))).put("taille", x.optLong("taille"))); }
            Set<String> prouves = new HashSet<>(); JSONArray refus = o.optJSONArray("refus"); for (int i = 0; refus != null && i < refus.length(); i++) { List<String> p = a.cachesDe(refus.getJSONObject(i).optInt("uid")); if (p.isEmpty()) continue; reg.refus(p.get(0), refus.getJSONObject(i).optLong("taille"), System.currentTimeMillis()); if (refus.getJSONObject(i).optBoolean("prouve")) prouves.add(p.get(0)); }
            reg.prouver(prouves); if (automatique) b.restes = o.optJSONArray("restesFaits") == null ? 0 : o.optJSONArray("restesFaits").length(); b.aVoir = a.aVoir();
            for (int i = 0; i < applis.length() && i < 3; i++) b.applis.add(applis.getJSONObject(i).optString("nom") + " : " + Calcul.taille(applis.getJSONObject(i).optLong("taille")));
            long annonce = 0; for (Dechet d : choisis) annonce += d.taille;
            reg.passage(new JSONObject().put("reussi", !b.interrompu && (!caches || reussi)).put("applis", applis).put("duree", System.currentTimeMillis() - debut).put("libreAvant", o.optLong("libreAvant")).put("libreApres", o.optLong("libreApres")).put("effaces", effaces).put("annonceSure", (caches ? Calcul.sur(Calcul.parts(a.caches, reg::ignoree, plan)) : 0) + annonce).put("annonce", (caches ? plan.liberer : 0) + annonce).put("date", b.date = System.currentTimeMillis()).put("caches", b.caches).put("dechets", b.dechets).put("auto", automatique).put("remarques", new JSONArray(b.remarques)), reussi);
            return b;
        } catch (JSONException e) { throw new IOException("Réponse illisible.", e); }
    }

    private static final java.util.Map<String, String> NOMS = new java.util.concurrent.ConcurrentHashMap<>();
    static String nom(Context c, String paquet) { return NOMS.computeIfAbsent(paquet, p -> lireNom(c, p)); }
    private static String lireNom(Context c, String paquet) {
        PackageManager pm = c.getPackageManager();
        try { ApplicationInfo i = pm.getApplicationInfo(paquet, 0); return pm.getApplicationLabel(i).toString(); } catch (PackageManager.NameNotFoundException e) { return paquet; }
    }

    private static void textes(JSONArray a, List<String> l) { for (int i = 0; a != null && i < a.length(); i++) l.add(a.optString(i)); }
}
