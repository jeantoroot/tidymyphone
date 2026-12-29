package perso.nettoyage;

import android.app.Activity;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Onglet Historique : totaux, mois, applis les plus allégées, puis chaque passage. */
final class Historique {
    private Historique() {}

    static void remplir(Activity z, Reglages r, LinearLayout l) {
        Ui.vider(l); l.addView(Ui.entete(z, "Historique")); JSONArray h = r.historique(); JSONObject c = r.cumul();
        if (h.length() == 0) { Ui.note(z, l, "Aucun nettoyage pour l'instant. Chaque passage apparaîtra ici, avec la place gagnée."); return; }

        LinearLayout haut = Ui.bandeau(z); long total = c.optLong("caches") + c.optLong("dechets"), photos = total / (4 * Calcul.MO); haut.addView(Ui.gros(z, Calcul.taille(total), 40));
        haut.addView(Ui.centre(z, "libérés depuis le " + format("d MMMM yyyy", c.optLong("depuis")), 15, R.color.blanc_doux));
        if (photos >= 10) { TextView d = Ui.centre(z, "La place d'environ " + String.format(Locale.FRENCH, "%,d", photos < 100 ? photos : photos / 10 * 10) + " photos", 15, R.color.rayon); d.setPadding(0, Ui.dp(z, 10), 0, 0); haut.addView(d); } l.addView(haut);

        LinearLayout t = Ui.carte(z); int n = c.optInt("nettoyages"), a = c.optInt("automatiques");
        t.addView(new Ui.Ligne(z, null).badge(R.drawable.ic_nettoyer, R.color.canard).dire("Nettoyages des caches", n == 0 ? "Aucun" : Ui.nombre(n, "réussi", "réussis") + ", dont " + a + " " + (a > 1 ? "automatiques" : "automatique") + "\n" + Calcul.taille(c.optLong("caches") / n) + " à chaque fois, en moyenne")); t.addView(Ui.trait(z));
        t.addView(new Ui.Ligne(z, null).badge(R.drawable.ic_caches, R.color.bleu).dire("Répartition", Calcul.taille(c.optLong("caches")) + " de caches, " + Calcul.taille(c.optLong("dechets")) + " de déchets" + (c.optLong("doublons") > 0 ? "\n" + Calcul.taille(c.optLong("doublons")) + " de doublons mis à la corbeille, en plus" : ""))); l.addView(t);

        Map<String, Long> mois = new LinkedHashMap<>(), applis = new LinkedHashMap<>(); Map<String, String> noms = new LinkedHashMap<>();
        for (int i = 0; i < h.length(); i++) {
            JSONObject o = h.optJSONObject(i); if (o == null) continue; mois.merge(format("MMMM yyyy", o.optLong("date")), o.optLong("caches") + o.optLong("dechets"), Long::sum); JSONArray x = o.optJSONArray("applis");
            for (int j = 0; x != null && j < x.length(); j++) { String p = x.optJSONObject(j).optString("paquet"); if (!p.isEmpty()) { applis.merge(p, x.optJSONObject(j).optLong("taille"), Long::sum); noms.putIfAbsent(p, x.optJSONObject(j).optString("nom")); } }
        }
        Ui.section(z, l, "Par mois"); t = Ui.carte(z); l.addView(t); long max = 1; for (long v : mois.values()) max = Math.max(max, v); int k = 0;
        for (Map.Entry<String, Long> e : mois.entrySet()) { if (k++ == 6) break; if (k > 1) t.addView(Ui.trait(z)); Ui.Ligne i = new Ui.Ligne(z, null).dire(Ui.majuscule(e.getKey()), Calcul.taille(e.getValue())); i.textes.addView(barre(z, (float) e.getValue() / max)); t.addView(i); }

        if (!applis.isEmpty()) {
            Ui.section(z, l, "Applis les plus allégées"); t = Ui.carte(z); l.addView(t); List<Map.Entry<String, Long>> tri = new ArrayList<>(applis.entrySet()); tri.sort((x, y) -> Long.compare(y.getValue(), x.getValue()));
            for (Map.Entry<String, Long> e : tri.subList(0, Math.min(5, tri.size()))) { if (t.getChildCount() > 0) t.addView(Ui.trait(z)); Ui.Ligne i = new Ui.Ligne(z, Ui.chevron(z)).dire(noms.get(e.getKey()), Calcul.taille(e.getValue()) + " en tout").action(() -> Appli.ouvrir(z, e.getKey())); Ui.icone(i.icone, e.getKey()); t.addView(i); }
        }

        Ui.section(z, l, "Passages"); t = Ui.carte(z); l.addView(t);
        for (int i = 0; i < h.length(); i++) { JSONObject o = h.optJSONObject(i); if (o == null) continue; if (t.getChildCount() > 0) t.addView(Ui.trait(z)); long q = o.optLong("date"); t.addView(new Ui.Ligne(z, Ui.chevron(z)).badge(o.has("doublons") ? R.drawable.ic_copies : o.optBoolean("auto") ? R.drawable.ic_jour : o.optLong("caches") == 0 && o.optJSONArray("effaces") != null && o.optJSONArray("effaces").length() > 0 ? R.drawable.ic_dechets : R.drawable.ic_nettoyer, o.has("doublons") ? R.color.violet : o.optBoolean("auto") ? R.color.vert : o.optLong("caches") == 0 && o.optJSONArray("effaces") != null && o.optJSONArray("effaces").length() > 0 ? R.color.corail : R.color.canard).dire(Ui.majuscule(Ui.date(q)), quoi(o)).action(() -> Detail.ouvrir(z, q))); }
    }

    private static View barre(Activity z, float part) {
        LinearLayout b = new LinearLayout(z); View v = new View(z); v.setBackground(Ui.forme(z, R.color.canard, 4)); b.addView(v, new LinearLayout.LayoutParams(0, Ui.dp(z, 8), Math.max(0.02f, part))); b.addView(new View(z), new LinearLayout.LayoutParams(0, 1, 1 - Math.max(0.02f, part)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = Ui.dp(z, 8); b.setLayoutParams(p); return b;
    }
    private static String format(String f, long t) { return new SimpleDateFormat(f, Locale.FRENCH).format(new Date(t)); }

    static String quoi(JSONObject o) {
        if (o.has("doublons")) { long d = o.optLong("doublons"); return d < 0 ? "Doublons remis en place : " + Calcul.taille(-d) : "Doublons mis à la corbeille : " + Calcul.taille(d); }
        List<String> l = new ArrayList<>(); if (o.optLong("caches") > 0) l.add(Calcul.taille(o.optLong("caches")) + " de caches"); if (o.optLong("dechets") > 0) l.add(Calcul.taille(o.optLong("dechets")) + " de déchets");
        int n = o.optJSONArray("effaces") == null ? 0 : o.optJSONArray("effaces").length(); if (l.isEmpty()) l.add(n > 0 ? Ui.nombre(n, "élément supprimé", "éléments supprimés") : "Rien à libérer");
        return (o.optBoolean("auto") ? "Automatique" : "À la main") + " : " + String.join(", ", l) + (o.optBoolean("reussi", true) ? "" : ". Pas terminé");
    }
}
