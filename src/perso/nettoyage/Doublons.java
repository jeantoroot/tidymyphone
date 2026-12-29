package perso.nettoyage;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Fichiers strictement identiques : une règle coche, la personne vérifie, et il en reste toujours un. */
public class Doublons extends Activity {
    private static volatile List<Copies.Groupe> groupes; private static boolean travail; private static String echec; private static Doublons visible;
    private static final String[] REGLES = {"Garder le mieux rangé (conseillé)", "Garder le plus récent", "Garder le plus ancien", "Tout décocher"};

    static boolean affiche(String c) { return taille(c) >= 0; }
    static long taille(String c) { List<Copies.Groupe> l = groupes; if (l != null) for (Copies.Groupe g : l) for (Copies.Copie k : g.copies) if (k.chemin.equals(c)) return g.taille; return -1; }

    private Reglages reg; private LinearLayout l; private Button bas;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); reg = new Reglages(this); LinearLayout racine = Ui.racine(this); l = Ui.colonne(this); ScrollView s = new ScrollView(this); s.addView(l); racine.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        bas = Ui.bouton(this, "", true, this::confirmer); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8)); racine.addView(bas, p);
        setContentView(racine); if (b == null && !travail) { groupes = null; chercher(); }
    }
    @Override protected void onResume() { super.onResume(); visible = this; afficher(); }
    @Override protected void onDestroy() { if (visible == this) visible = null; super.onDestroy(); }

    private interface Tache { void faire(Context c) throws Exception; }
    private void lancer(Tache t) {
        if (travail) return; travail = true; echec = null; Context c = getApplicationContext(); afficher();
        Ui.FOND.execute(() -> {
            String x = null; try { t.faire(c); } catch (Exception e) { x = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); android.util.Log.w("Nettoyage", "doublons", e); }
            String y = x; Ui.ECRAN.post(() -> { travail = false; echec = y; if (visible != null) visible.afficher(); });
        });
    }

    private void chercher() { lancer(Doublons::lire); }
    private static void lire(Context c) throws Exception {
        JSONArray a = new JSONArray(Pont.appeler(c, INettoyeur::doublons)); List<Copies.Groupe> r = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); Copies.Groupe g = new Copies.Groupe(o.getLong("taille")); JSONArray k = o.getJSONArray("copies");
            for (int j = 0; j < k.length(); j++) g.copies.add(new Copies.Copie(k.getJSONObject(j).getString("chemin"), k.getJSONObject(j).getLong("date"))); r.add(g);
        }
        groupes = r;
    }

    private TextView note(String t) { TextView v = Ui.texte(this, t, 14, R.color.discret); v.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), Ui.dp(this, 16)); l.addView(v); return v; }

    private void afficher() {
        if (!Ui.vivante(this)) return; Ui.vider(l); l.addView(Ui.titre(this, "Doublons")); List<Copies.Groupe> gs = groupes;
        JSONArray corbeille = reg.corbeille(System.currentTimeMillis());
        if (!travail && corbeille.length() > 0) {
            long t = 0; for (int i = 0; i < corbeille.length(); i++) t += corbeille.optJSONObject(i).optLong("taille");
            LinearLayout c = Ui.carte(this); c.addView(new Ui.Ligne(this, Ui.chevron(this)).dire("Corbeille : " + Ui.nombre(corbeille.length(), "fichier", "fichiers"), Calcul.taille(t) + ", effacés par Android après " + Copies.JOURS + " jours. Toucher pour tout remettre en place.").action(this::restaurer)); l.addView(c);
        }
        bas.setVisibility(View.GONE);
        if (travail) { note("Un instant, le contenu des fichiers est comparé."); return; }
        if (echec != null || gs == null) { note(echec == null ? "Pas encore analysé." : echec); l.addView(marge(Ui.bouton(this, "Réessayer", false, this::chercher))); return; }
        if (gs.isEmpty()) { note("Aucun fichier en double de plus de 100 Ko."); return; }
        long gain = 0; int trop = 0; for (Copies.Groupe g : gs) { trop += g.copies.size() - 1; gain += g.taille * (g.copies.size() - 1); }
        note(Ui.nombre(trop, "copie en trop", "copies en trop") + ", " + Calcul.taille(gain) + ". Même contenu exactement : deux photos qui se ressemblent n'y sont pas. Il reste toujours au moins un exemplaire.");
        l.addView(marge(Ui.bouton(this, "Cocher avec une règle", false, this::regle)));
        for (Copies.Groupe g : gs) groupe(g);
        bas.setVisibility(View.VISIBLE); compter();
    }

    private View marge(View v) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12)); v.setLayoutParams(p); return v; }

    private void groupe(Copies.Groupe g) {
        LinearLayout c = Ui.carte(this); String p = g.copies.get(0).chemin;
        c.addView(new Ui.Ligne(this, Ui.chevron(this)).dire(p.substring(p.lastIndexOf('/') + 1), g.copies.size() + " exemplaires de " + Calcul.taille(g.taille) + ". Toucher pour ouvrir.").action(() -> ouvrir(p)));
        for (Copies.Copie k : g.copies) {
            c.addView(Ui.trait(this)); CheckBox x = new CheckBox(this); x.setClickable(false); x.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); x.setChecked(k.enlever);
            int f = k.chemin.lastIndexOf('/'); Ui.Ligne i = new Ui.Ligne(this, x).dire(dossier(f < 0 ? "" : k.chemin.substring(0, f)), k.chemin.substring(f + 1) + "\nEnregistré ici " + Ui.date(k.date)); i.setStateDescription(k.enlever ? "à enlever" : "gardé");
            i.action(() -> {
                if (!k.enlever && g.restantes() == 1) { Ui.dire(this, "Il en reste toujours un", "C'est le dernier exemplaire. Pour enlever celui-ci, décoche d'abord un autre."); return; }
                k.enlever = !k.enlever; x.setChecked(k.enlever); i.setStateDescription(k.enlever ? "à enlever" : "gardé"); compter();
            });
            c.addView(i);
        }
        l.addView(c);
    }

    private static String dossier(String d) { return d.isEmpty() ? "Stockage" : d.startsWith("Android/media/com.whatsapp/") ? "WhatsApp" + d.substring(d.lastIndexOf('/')) : d.equals("Download") ? "Téléchargements" : d.replaceFirst("^Download/", "Téléchargements/"); }

    private void compter() {
        int n = 0; long t = 0; for (Copies.Groupe g : groupes) for (Copies.Copie k : g.copies) if (k.enlever) { n++; t += g.taille; }
        bas.setEnabled(n > 0); bas.setText(n == 0 ? "Rien de coché" : "Mettre à la corbeille : " + Ui.nombre(n, "copie", "copies") + ", " + Calcul.taille(t));
    }

    private void regle() {
        new AlertDialog.Builder(this).setTitle("Quel exemplaire garder ?").setItems(REGLES, (d, n) -> {
            for (Copies.Groupe g : groupes) if (n == 3) for (Copies.Copie k : g.copies) k.enlever = false; else Copies.cocher(g, n);
            afficher();
        }).setNegativeButton("Annuler", null).setNeutralButton("Explications", (d, w) -> Ui.dire(this, "Les règles", "Mieux rangé : garde celui d'un dossier à toi (photos, documents), puis d'un sous-dossier de Téléchargements, puis de WhatsApp. Celui en vrac dans Téléchargements part en premier. Un fichier gardé seulement dans WhatsApp disparaît si tu effaces la discussion avec ses médias.\n\nPlus récent ou plus ancien : la date est celle où le fichier a été enregistré à cet endroit, pas celle de la photo. Elle est donc peu fiable pour WhatsApp et les téléchargements.\n\nLes sonneries, les sauvegardes et les fichiers internes des applis ne sont jamais proposés.")).show();
    }

    private void confirmer() {
        int n = 0, w = 0; long t = 0; for (Copies.Groupe g : groupes) for (Copies.Copie k : g.copies) if (k.enlever) { n++; t += g.taille; if (k.chemin.startsWith("Android/media/com.whatsapp/")) w++; }
        String m = Ui.nombre(n, "copie", "copies") + ", " + Calcul.taille(t) + ". Le contenu est vérifié une dernière fois, et un exemplaire de chaque reste en place.\n\nLa place sera libérée après " + Copies.JOURS + " jours. D'ici là, tu peux tout remettre depuis cet écran." + (w == 0 ? "" : "\n\n" + Ui.nombre(w, "fichier ne s'affichera plus", "fichiers ne s'afficheront plus") + " dans sa discussion WhatsApp.");
        new AlertDialog.Builder(this).setTitle("Mettre à la corbeille ?").setMessage(m).setNegativeButton("Annuler", null).setPositiveButton("Mettre à la corbeille", (d, x) -> ecarter()).show();
    }

    private void ecarter() {
        List<Copies.Groupe> gs = groupes; lancer(c -> {
            JSONArray o = new JSONArray(), prevus = new JSONArray(); int demandes = 0; long t = System.currentTimeMillis(); Reglages r = new Reglages(c); JSONArray avant = r.corbeille(t);
            for (Copies.Groupe g : gs) {
                JSONArray garder = new JSONArray(), enlever = new JSONArray(); for (Copies.Copie k : g.copies) if (k.enlever) { enlever.put(new JSONObject().put("chemin", k.chemin).put("date", k.date)); prevus.put(new JSONObject().put("corbeille", Copies.nomCorbeille(k.chemin, t)).put("origine", k.chemin).put("taille", g.taille).put("date", t)); demandes++; } else garder.put(k.chemin);
                if (enlever.length() > 0) o.put(new JSONObject().put("taille", g.taille).put("garder", garder).put("enlever", enlever));
            }
            String ordre = new JSONObject().put("quand", t).put("groupes", o).toString(); r.corbeille(plus(avant, prevus));       // noté avant : si Shizuku s'arrête en route, tout reste récupérable
            JSONArray faits = new JSONArray(Pont.appeler(c, n -> n.ecarter(ordre))); r.corbeille(plus(avant, faits)); noter(r, faits, 1);
            int laisses = demandes - faits.length(); groupes = null; lire(c);
            if (laisses > 0) Ui.ECRAN.post(() -> { if (visible != null) Ui.dire(visible, "À savoir", Ui.nombre(laisses, "copie laissée", "copies laissées") + " en place : le fichier ou son double a changé entre-temps."); });
        });
    }

    private static void noter(Reglages r, JSONArray l, int sens) throws org.json.JSONException {
        long t = 0; JSONArray n = new JSONArray(); for (int i = 0; i < l.length(); i++) { t += l.getJSONObject(i).getLong("taille"); if (i < 60) n.put(l.getJSONObject(i).getString("origine")); }
        if (t > 0) r.passage(new JSONObject().put("date", System.currentTimeMillis()).put("doublons", sens * t).put("effaces", n), false);
    }

    private static JSONArray plus(JSONArray a, JSONArray b) { JSONArray r = new JSONArray(); for (int i = 0; i < a.length(); i++) r.put(a.opt(i)); for (int i = 0; i < b.length(); i++) r.put(b.opt(i)); return r; }

    private void restaurer() {
        new AlertDialog.Builder(this).setTitle("Tout remettre en place ?").setNegativeButton("Annuler", null).setPositiveButton("Remettre", (d, x) -> lancer(c -> {
            Reglages r = new Reglages(c); JSONArray l = r.corbeille(System.currentTimeMillis()); String ordre = l.toString(); JSONArray reste = new JSONArray(Pont.appeler(c, n -> n.remettre(ordre))); r.corbeille(reste); noter(r, l, -1); if (reste.length() > 0) noter(r, reste, 1); groupes = null; lire(c);
            if (reste.length() > 0) Ui.ECRAN.post(() -> { if (visible != null) Ui.dire(visible, "À savoir", Ui.nombre(reste.length(), "fichier n'a pas pu être remis", "fichiers n'ont pas pu être remis") + " en place."); });
        })).show();
    }

    private void ouvrir(String chemin) {
        Uri u = Lecture.adresse(chemin); Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(u, getContentResolver().getType(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivity(i); } catch (ActivityNotFoundException e) { Ui.dire(this, "Impossible d'ouvrir", "Aucune appli ne sait ouvrir ce fichier."); }
    }
}
