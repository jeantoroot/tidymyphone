package perso.nettoyage;

import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.telecom.TelecomManager;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Choix de la personne et souvenirs des passages. Reste sur le téléphone. */
final class Reglages {
    private final Context c; private final SharedPreferences p; private Set<String> roles;
    Reglages(Context c) { this.c = c.getApplicationContext(); p = this.c.getSharedPreferences("nettoyage", Context.MODE_PRIVATE); }

    boolean auto() { return p.getBoolean("auto", false); }
    void auto(boolean v) { p.edit().putBoolean("auto", v).putLong("active", v ? System.currentTimeMillis() : 0).apply(); }
    /** Rappel de nettoyer, seulement quand l'automatique est coupé. */
    boolean rappel() { return !auto() && p.getBoolean("rappel", false); }
    void rappel(boolean v) { p.edit().putBoolean("rappel", v).putLong("rappele", System.currentTimeMillis()).apply(); }
    long referenceRappel() { return Math.max(dernier(), p.getLong("rappele", 0)); }
    void rappele(long t) { p.edit().putLong("rappele", t).apply(); }

    /** Place laissée aux caches les plus récents, pour que les applis restent rapides. */
    long garder() { return p.getLong("garder", Calcul.GO); }
    void garder(long v) { p.edit().putLong("garder", v).apply(); }

    /** Jour du passage automatique (Calendar, 0 = peu importe), heure de début, batterie minimum. */
    int jour() { return p.getInt("jour", java.util.Calendar.SUNDAY); }
    void jour(int v) { p.edit().putInt("jour", v).apply(); }
    int heure() { return p.getInt("heure", 7); }      // après la nuit : l'économie d'énergie maximale met alors Shizuku en pause
    void heure(int v) { p.edit().putInt("heure", v).apply(); }
    int batterie() { return p.getInt("batterie", 30); }
    void batterie(int v) { p.edit().putInt("batterie", v).apply(); }
    boolean enCharge() { return p.getBoolean("enCharge", false); }
    void enCharge(boolean v) { p.edit().putBoolean("enCharge", v).apply(); }
    boolean aFaire(long m) { java.util.Calendar k = java.util.Calendar.getInstance(); k.setTimeInMillis(m); return Rythme.aFaire(auto(), dernier(), reference(), m, jour(), heure(), k.get(java.util.Calendar.DAY_OF_WEEK), k.get(java.util.Calendar.HOUR_OF_DAY)); }
    long prochain(long m) { return Rythme.prochain(auto(), dernier(), reference(), m, jour(), heure()); }
    /** Pourquoi le dernier essai automatique n'a rien fait ; vide si tout va bien. */
    String report() { return p.getString("report", ""); }
    void report(String s) { p.edit().putString("report", s).apply(); }

    /** Fin de nettoyage en couleur, notification du passage automatique, astuces de l'accueil. */
    boolean option(String nom) { return p.getBoolean(nom, true); }
    void option(String nom, boolean v) { p.edit().putBoolean(nom, v).apply(); }
    String majVue() { return p.getString("majVue", ""); }
    void majVue(String v) { p.edit().putString("majVue", v).apply(); }
    boolean visite() { return !p.getBoolean("visite", false) && dernier() == 0 && !auto(); }
    void visiteFaite() { p.edit().putBoolean("visite", true).apply(); }

    /** Caches qu'Android n'a pas voulu vider, retenus deux mois. Messages et Yandex : constaté le 28/12/2026. */
    private static final Set<String> REFUS = Set.of("com.google.android.apps.messaging", "com.yandex.browser");
    void appliquerRefus(java.util.Collection<Calcul.Cache> l, long maintenant) {
        JSONObject o = refus(); for (Calcul.Cache c : l) for (String k : c.paquets) { JSONObject x = o.optJSONObject(k); if (REFUS.contains(k)) c.fixe = c.taille; else if (x != null && maintenant - x.optLong("date") < 60 * Regles.JOUR) c.fixe = Math.min(c.taille, x.optLong("taille")); }
    }
    /** Caches déjà vus se vider pour de bon. Applis Morphe : constaté les 27 et 28/12/2026. */
    private static final Set<String> PROUVES = Set.of("app.morphe.android.youtube", "app.morphe.android.apps.youtube.music", "app.morphe.manager");
    void appliquerPreuves(java.util.Collection<Calcul.Cache> l) { Set<String> s = p.getStringSet("prouves", Set.of()); for (Calcul.Cache c : l) c.prouve = c.paquets.stream().anyMatch(k -> s.contains(k) || PROUVES.contains(k)); }
    void prouver(Set<String> paquets) { if (paquets.isEmpty()) return; Set<String> s = new HashSet<>(p.getStringSet("prouves", Set.of())); s.addAll(paquets); p.edit().putStringSet("prouves", s).apply(); }
    void refus(String paquet, long taille, long maintenant) { JSONObject o = refus(); try { if (taille > 0) o.put(paquet, new JSONObject().put("taille", taille).put("date", maintenant)); else o.remove(paquet); } catch (JSONException e) { throw new IllegalStateException(e); } p.edit().putString("refus", o.toString()).apply(); }
    private JSONObject refus() { try { return new JSONObject(p.getString("refus", "{}")); } catch (JSONException e) { return new JSONObject(); } }

    long dernier() { return p.getLong("dernier", 0); }
    /** Point de départ du rythme : dernier passage réussi, ou mise en route du nettoyage automatique. */
    long reference() { return Math.max(dernier(), p.getLong("active", 0)); }
    long derniereAlerte() { return p.getLong("alerte", 0); }
    void alerte(long t) { p.edit().putLong("alerte", t).apply(); }

    Set<String> ignorees() { return new HashSet<>(p.getStringSet("ignorees", Set.of())); }
    Set<String> autorisees() { return new HashSet<>(p.getStringSet("autorisees", Set.of())); }
    boolean ignoree(String paquet) { return Regles.ignoree(paquet, roles(), p.getStringSet("ignorees", Set.of()), p.getStringSet("autorisees", Set.of())); }
    String protection(String paquet) { return Regles.protection(paquet, roles()); }
    void ignorer(String paquet, boolean oui) {
        Set<String> i = ignorees(), a = autorisees(); boolean office = protection(paquet) != null;
        i.remove(paquet); a.remove(paquet);
        if (oui && !office) i.add(paquet); else if (!oui && office) a.add(paquet);
        p.edit().putStringSet("ignorees", i).putStringSet("autorisees", a).apply();
    }

    /** Applis peu ouvertes à garder : plus proposées. */
    Set<String> gardees() { return p.getStringSet("gardees", Set.of()); }
    void garderAppli(String paquet) { Set<String> g = new HashSet<>(gardees()); g.add(paquet); p.edit().putStringSet("gardees", g).apply(); }

    /** Échecs de suite du passage automatique : combien, et depuis quand. */
    int echecs() { return p.getInt("echecs", 0); }
    long echecDepuis() { return p.getLong("echecDepuis", 0); }
    void echec(long t) { p.edit().putInt("echecs", echecs() + 1).putLong("echecDepuis", echecs() == 0 ? t : echecDepuis()).apply(); }
    /** Depuis quand un passage dû attend que l'écran s'éteigne. */
    long attente(long t) { long a = p.getLong("attente", 0); if (a == 0 || a > t) p.edit().putLong("attente", a = t).apply(); return a; }

    /** Restes d'applis décochés à la main : ils ne repartent plus seuls. */
    Set<String> gardes() { return p.getStringSet("gardes", Set.of()); }
    void garde(String cle, boolean oui) { Set<String> g = new HashSet<>(gardes()); if (oui ? g.add(cle) : g.remove(cle)) p.edit().putStringSet("gardes", g).remove("vus").apply(); }

    /** Doublons mis de côté depuis moins de 30 jours ; ensuite, Android les a effacés. */
    JSONArray corbeille(long maintenant) {
        JSONArray r = new JSONArray();
        try { JSONArray a = new JSONArray(p.getString("corbeille", "[]")); for (int i = 0; i < a.length(); i++) if (maintenant - a.getJSONObject(i).getLong("date") < Copies.JOURS * Regles.JOUR) r.put(a.getJSONObject(i)); } catch (JSONException e) { /* liste vide */ }
        return r;
    }
    void corbeille(JSONArray a) { p.edit().putString("corbeille", a.toString()).commit(); }

    JSONArray historique() { try { return new JSONArray(p.getString("historique", "[]")); } catch (JSONException e) { return new JSONArray(); } }
    /** Totaux depuis le premier passage : ils survivent à l'historique, limité à 100 lignes. */
    JSONObject cumul() {
        String t = p.getString("cumul", null); if (t != null) try { return new JSONObject(t); } catch (JSONException e) { /* recalculé */ }
        JSONObject c = new JSONObject(); JSONArray h = historique();
        for (int i = h.length() - 1; i >= 0; i--) { JSONObject o = h.optJSONObject(i); if (o != null) ajouter(c, o, o.optLong("caches") > 0); }      // versions d'avant : seul un vidage de caches était un nettoyage
        return c;
    }
    private static void ajouter(JSONObject c, JSONObject o, boolean nettoyage) {
        try {
            for (String k : new String[] {"caches", "dechets", "doublons"}) c.put(k, Math.max(0, c.optLong(k) + o.optLong(k)));
            if (!c.has("depuis")) c.put("depuis", o.optLong("date"));
            if (nettoyage) c.put("nettoyages", c.optInt("nettoyages") + 1).put("automatiques", c.optInt("automatiques") + (o.optBoolean("auto") ? 1 : 0));
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    void passage(JSONObject o, boolean reussi) {
        JSONObject c1 = cumul(); ajouter(c1, o, reussi);
        JSONArray a = historique(), n = new JSONArray(); n.put(o); for (int i = 0; i < a.length() && i < 99; i++) n.put(a.opt(i));
        SharedPreferences.Editor e = p.edit().putString("historique", n.toString()).putString("cumul", c1.toString()); if (reussi) e.putLong("dernier", o.optLong("date")).putLong("alerte", 0).remove("report").remove("echecs").remove("echecDepuis").remove("attente"); e.commit();
        if (reussi) c.getSystemService(android.app.NotificationManager.class).cancelAll();
    }

    /** Clavier, écran d'accueil, téléphone, accessibilité : les applis dont le téléphone se sert en permanence. */
    synchronized Set<String> roles() {
        if (roles != null) return roles;
        Set<String> r = new HashSet<>(); ContentResolver cr = c.getContentResolver();
        composant(r, Settings.Secure.getString(cr, Settings.Secure.DEFAULT_INPUT_METHOD));
        String acc = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES); if (acc != null) for (String s : acc.split(":")) composant(r, s);
        ResolveInfo h = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        if (h != null) r.add(h.activityInfo.packageName);
        try { TelecomManager t = c.getSystemService(TelecomManager.class); if (t != null && t.getDefaultDialerPackage() != null) r.add(t.getDefaultDialerPackage()); } catch (RuntimeException ignore) {}
        r.remove("android"); return roles = r;
    }
    private static void composant(Set<String> r, String s) { ComponentName n = s == null ? null : ComponentName.unflattenFromString(s); if (n != null) r.add(n.getPackageName()); }
}
