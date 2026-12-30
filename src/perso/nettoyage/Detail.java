package perso.nettoyage;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import org.json.JSONArray;
import org.json.JSONObject;

/** Un passage de l'historique, en entier. */
public class Detail extends Activity {
    static void ouvrir(Activity a, long date) { a.startActivity(new Intent(a, Detail.class).putExtra("date", date)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); LinearLayout l = Ui.page(this); JSONObject o = null; JSONArray h = new Reglages(this).historique(); long quand = getIntent().getLongExtra("date", 0);
        for (int i = 0; i < h.length() && o == null; i++) if (h.optJSONObject(i) != null && h.optJSONObject(i).optLong("date") == quand) o = h.optJSONObject(i);
        if (o == null) { finish(); return; }
        String d = Ui.date(quand); l.addView(Ui.titre(this, Character.toUpperCase(d.charAt(0)) + d.substring(1))); boolean doublons = o.has("doublons"); LinearLayout c = Ui.carte(this); l.addView(c);
        if (doublons) ligne(c, Historique.quoi(o), o.optLong("doublons") < 0 ? "" : "Récupérables 30 jours, depuis l'écran Doublons");
        else {
            ligne(c, "Place gagnée", Calcul.taille(o.optLong("caches") + o.optLong("dechets"))); ligne(c, "Répartition", Calcul.taille(o.optLong("caches")) + " de caches, " + Calcul.taille(o.optLong("dechets")) + " de déchets");
            if (o.has("annonce")) ligne(c, "Annoncé avant", (o.has("annonceSure") && o.optLong("annonceSure") < o.optLong("annonce") * 0.85 ? "De " + Calcul.taille(o.optLong("annonceSure")) + " à " : "Environ ") + Calcul.taille(o.optLong("annonce")));
            ligne(c, "Lancement", (o.optBoolean("auto") ? "Automatique" : "À la main") + (o.has("duree") ? ", en " + duree(o.optLong("duree")) : "") + (o.optBoolean("reussi", true) ? "" : ". Pas terminé"));
            if (o.has("libreApres")) ligne(c, "Place libre", Calcul.taille(o.optLong("libreAvant")) + " avant, " + Calcul.taille(o.optLong("libreApres")) + " après");
        }

        JSONArray a = o.optJSONArray("applis");
        if (!doublons && o.optLong("caches") > 0) {
            Ui.section(this, l, "Caches vidés, par appli"); c = Ui.carte(this); l.addView(c); long somme = 0;
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject x = a.optJSONObject(i); String p = x.optString("paquet"); somme += x.optLong("taille"); if (c.getChildCount() > 0) c.addView(Ui.trait(this));
                Ui.Ligne n = new Ui.Ligne(this, p.isEmpty() ? null : Ui.chevron(this)).dire(x.optString("nom"), Calcul.taille(x.optLong("taille")) + (x.has("avant") ? " sur " + Calcul.taille(x.optLong("avant")) : "")); if (!p.isEmpty()) { Ui.icone(n.icone, p); n.action(() -> Appli.ouvrir(this, p)); } c.addView(n);
            }
            long autres = o.optLong("caches") - somme; if (a == null) ligne(c, "Pas de détail", "Le détail par appli est gardé depuis la version 1.6."); else if (autres > Calcul.MO) ligne(c, "Autres applis", Calcul.taille(autres));
        }

        JSONArray e = o.optJSONArray("effaces");
        if (e != null && e.length() > 0) {
            Ui.section(this, l, doublons ? "Fichiers" : "Supprimés"); c = Ui.carte(this); l.addView(c);
            for (int i = 0; i < e.length(); i++) { JSONObject x = e.optJSONObject(i); if (x == null) ligne(c, e.optString(i), ""); else ligne(c, x.optString("nom"), x.optString("quoi") + (x.optLong("taille") > 0 ? " · " + Calcul.taille(x.optLong("taille")) : "")); }
        }
        JSONArray r = o.optJSONArray("remarques"); if (r != null && r.length() > 0) { Ui.section(this, l, "À savoir"); c = Ui.carte(this); l.addView(c); for (int i = 0; i < r.length(); i++) ligne(c, r.optString(i), ""); }
    }

    private void ligne(LinearLayout c, String t, String d) { if (c.getChildCount() > 0) c.addView(Ui.trait(this)); c.addView(new Ui.Ligne(this, null).dire(t, d)); }
    private static String duree(long ms) { long s = Math.max(1, ms / 1000); return s < 60 ? s + " s" : s / 60 + " min " + s % 60 + " s"; }
}
