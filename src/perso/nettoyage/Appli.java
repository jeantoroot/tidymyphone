package perso.nettoyage;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;

/** Une appli : son cache, ce qui en partirait, ce qu'il contient, et ce qui en est déjà parti. */
public class Appli extends Activity {
    private String paquet; private Reglages reg; private Calcul.Cache cache; private LinearLayout contenu; private Ui.Ligne part, choix; private Switch s;

    static void ouvrir(Activity a, String paquet) { a.startActivity(new Intent(a, Appli.class).putExtra("paquet", paquet)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); reg = new Reglages(this); paquet = getIntent().getStringExtra("paquet"); if (paquet == null) { finish(); return; } LinearLayout l = Ui.page(this); l.addView(Ui.titre(this, Moteur.nom(this, paquet)));
        if (Accueil.analyse != null) for (Calcul.Cache c : Accueil.analyse.caches) if (c.paquets.contains(paquet)) cache = c;
        LinearLayout c = Ui.carte(this); l.addView(c); Ui.Ligne t = new Ui.Ligne(this, null).dire("Cache", cache == null ? "Pas mesuré" : Calcul.taille(cache.taille) + (cache.paquets.size() > 1 ? ", partagé avec des applis sœurs" : "")); Ui.icone(t.icone, paquet); c.addView(t); c.addView(Ui.trait(this));
        c.addView(part = new Ui.Ligne(this, null)); c.addView(Ui.trait(this));
        s = Ui.teinter(new Switch(this)); s.setClickable(false); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); c.addView(choix = new Ui.Ligne(this, s).action(() -> { reg.ignorer(paquet, !reg.ignoree(paquet)); afficher(); }));

        Ui.section(this, l, "Contenu"); contenu = Ui.carte(this); l.addView(contenu); contenu.addView(new Ui.Ligne(this, null).dire("Lecture", "Quelques instants")); lire();

        Ui.section(this, l, "Déjà nettoyée"); c = Ui.carte(this); l.addView(c); JSONArray h = reg.historique();
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i); JSONArray a = o == null ? null : o.optJSONArray("applis");
            for (int j = 0; a != null && j < a.length(); j++) if (paquet.equals(a.optJSONObject(j).optString("paquet"))) {
                if (c.getChildCount() > 0) c.addView(Ui.trait(this)); long d = o.optLong("date"); c.addView(new Ui.Ligne(this, Ui.chevron(this)).dire(Ui.majuscule(Ui.date(d)), Calcul.taille(a.optJSONObject(j).optLong("taille")) + " libérés").action(() -> Detail.ouvrir(this, d)));
            }
        }
        if (c.getChildCount() == 0) c.addView(new Ui.Ligne(this, null).dire("Rien d'enregistré", "Les prochains nettoyages apparaîtront ici."));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 4)); l.addView(Ui.bouton(this, "Fiche Android de l'appli", true, () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", paquet, null)))), p);
        Ui.note(this, l, "Pour vider seulement cette appli : sa fiche, puis Stockage, puis « Vider le cache ».");
        afficher();
    }

    private void afficher() {
        boolean i = reg.ignoree(paquet); String m = reg.protection(paquet); long v = 0;
        if (cache != null) { Calcul.Plan p = Accueil.analyse == null ? null : Accueil.analyse.plan(reg); if (p != null) v = Calcul.parts(Accueil.analyse.caches, reg::ignoree, p).getOrDefault(cache, 0L); }
        part.dire("À libérer maintenant", i ? "Rien, elle est ignorée" + (m == null ? "" : " d'office : " + m) : v == 0 ? "Rien pour l'instant" : "Environ " + Calcul.taille(v) + ", les fichiers les plus anciens");
        s.setChecked(!i); choix.setStateDescription(i ? "désactivé" : "activé"); choix.dire("Nettoyer cette appli", i ? "Non. Son cache n'est pas touché, et le nettoyage peut s'arrêter plus tôt pour le protéger." : "Oui. Ses comptes, ses réglages et ses données ne sont jamais touchés." + (m == null ? "" : "\nProtection retirée à la main."));
    }

    private void lire() {
        android.content.Context c = getApplicationContext();
        Ui.FOND.execute(() -> {
            JSONObject o = null; try { o = new JSONObject(Pont.appeler(c, n -> n.contenu(paquet))); } catch (Exception e) { android.util.Log.w("Nettoyage", "contenu", e); }
            JSONObject r = o; Ui.ECRAN.post(() -> { if (Ui.vivante(this)) montrer(r); });
        });
    }

    private void montrer(JSONObject o) {
        Ui.vider(contenu); if (o == null || !o.has("cache")) { contenu.addView(new Ui.Ligne(this, null).dire("Lecture impossible", "Réessaie dans un instant.")); return; }
        long ext = o.optLong("externe"), tout = o.optLong("cache"); JSONArray l = o.optJSONArray("elements");
        ligne("Appli elle-même", Calcul.taille(o.optLong("appli")) + ", jamais touchée"); ligne("Ses données", Calcul.taille(Math.max(0, o.optLong("donnees") - tout)) + ", jamais touchées");
        ligne("Cache interne", Calcul.taille(Math.max(0, tout - ext)) + ". Android n'en montre pas les fichiers."); ligne("Cache visible", ext < 1000 ? "Vide" : Calcul.taille(ext) + ", dans le stockage du téléphone");
        for (int i = 0; l != null && i < l.length(); i++) { JSONObject x = l.optJSONObject(i); int n = x.optInt("fichiers"); ligne(x.optString("nom"), Calcul.taille(x.optLong("taille")) + " · " + Ui.nombre(n, "fichier", "fichiers")); }
    }
    private void ligne(String t, String d) { if (contenu.getChildCount() > 0) contenu.addView(Ui.trait(this)); contenu.addView(new Ui.Ligne(this, null).dire(t, d)); }
}
