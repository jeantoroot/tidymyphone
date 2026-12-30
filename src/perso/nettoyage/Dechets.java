package perso.nettoyage;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Restes d'applis supprimées et installateurs inutiles, à cocher. Rien n'est effacé depuis cet écran. */
public class Dechets extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); LinearLayout racine = Ui.racine(this), l = Ui.colonne(this); ScrollView s = new ScrollView(this); s.addView(l); racine.addView(s, new LinearLayout.LayoutParams(-1, -1)); l.addView(Ui.titre(this, "Déchets"));
        List<Moteur.Dechet> restes = new ArrayList<>(), apks = new ArrayList<>(), vides = new ArrayList<>(); if (Accueil.analyse != null) for (Moteur.Dechet d : Accueil.analyse.dechets) (d.installateur ? apks : d.vide || d.fichiers == 0 ? vides : restes).add(d);
        apks.sort((x, y) -> y.sens - x.sens);         // ce qui peut partir d'abord
        note(l, "Ce qui est coché part avec le bouton en bas, sans toucher aux caches, ou au prochain « Nettoyer maintenant ». Le nettoyage automatique supprime seul les restes d'applis, sauf ceux à vérifier. Tout ce qui n'est pas coché attend ton choix.");
        groupe(l, "Restes d'applis supprimées", "Dossiers laissés par des applis qui ne sont plus sur le téléphone. Ceux qui semblent contenir des photos, des documents ou des sauvegardes ne sont pas cochés. Un reste que tu décoches est gardé pour de bon.", restes, null);
        groupe(l, "Installateurs", "Fichiers d'installation d'applis, dans le dossier Téléchargements. La suggestion ne coche rien : à toi de choisir.", apks, null);
        groupe(l, "Dossiers vides", "Ils ne prennent presque pas de place. Une appli peut s'en servir plus tard, et le recréera alors. Les dossiers des applis installées ne sont pas proposés.", vides, () -> { boolean v = false; for (Moteur.Dechet d : vides) v |= !d.choisi; for (Moteur.Dechet d : vides) d.choisi = v; recreate(); });
        if (!restes.isEmpty() || !apks.isEmpty() || !vides.isEmpty()) bouton(l, "Supprimer ce qui est coché", true, this::confirmer);
        setContentView(racine);
    }

    private void bouton(LinearLayout l, String t, boolean fort, Runnable r) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Ui.dp(this, 20), 0, Ui.dp(this, 20), Ui.dp(this, 12)); l.addView(Ui.bouton(this, t, fort, r), p); }

    private void confirmer() {
        if (Accueil.analyse == null) return; List<Moteur.Dechet> l = Accueil.analyse.choisis(); if (l.isEmpty()) { Ui.dire(this, "Rien de coché", "Coche d'abord ce que tu veux supprimer."); return; }
        StringBuilder m = new StringBuilder("Effacés définitivement (" + Calcul.taille(Accueil.analyse.tailleChoisie()) + ") :\n"); for (int i = 0; i < l.size() && i < 12; i++) m.append("• ").append(nom(this, l.get(i))).append('\n'); if (l.size() > 12) m.append("et ").append(l.size() - 12).append(" autres\n");
        new android.app.AlertDialog.Builder(this).setTitle("Supprimer ?").setMessage(m.toString().trim()).setNegativeButton("Annuler", null).setPositiveButton("Supprimer", (d, w) -> { Accueil.aSupprimer = l; startActivity(new android.content.Intent(this, Accueil.class)); finish(); }).show();
    }

    private TextView note(LinearLayout l, String t) { TextView v = Ui.texte(this, t, 14, R.color.discret); v.setPadding(Ui.dp(this, 24), 0, Ui.dp(this, 24), Ui.dp(this, 16)); l.addView(v); return v; }

    private void groupe(LinearLayout l, String titre, String explication, List<Moteur.Dechet> ds, Runnable tout) {
        TextView t = Ui.texte(this, titre, 17, R.color.texte); t.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), Ui.dp(this, 2)); t.setAccessibilityHeading(true); l.addView(t); note(l, explication); if (tout != null && !ds.isEmpty()) bouton(l, "Tout cocher ou décocher", false, tout);
        LinearLayout c = Ui.carte(this); l.addView(c); if (ds.isEmpty()) { c.addView(new Ui.Ligne(this, null).dire(Accueil.analyse == null ? "Pas encore analysé" : "Rien trouvé", "")); return; }
        for (Moteur.Dechet d : ds) {
            if (c.getChildCount() > 0) c.addView(Ui.trait(this));
            CheckBox k = new CheckBox(this); k.setChecked(d.choisi); k.setClickable(false); k.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            String x = d.vide ? d.chemin : d.installateur ? Calcul.taille(d.taille) + " · " + d.nom + " " + d.version + "\n" + Conseil.titre(d.sens) + " : " + d.raison
                : (d.fichiers == 0 ? "Vide" : Calcul.taille(d.taille) + " · " + Ui.nombre(d.fichiers, "fichier", "fichiers")) + " · " + ou(d) + (d.exemples.isEmpty() ? "" : "\nPar exemple : " + String.join(", ", d.exemples.subList(0, Math.min(2, d.exemples.size())))) + (d.doute == null || d.fichiers == 0 ? "" : "\n" + (d.doute.equals(Moteur.GARDE) ? "Gardé à ta demande" : "À vérifier : " + d.doute));
            Ui.Ligne i = new Ui.Ligne(this, k).dire(d.installateur || d.vide ? new File(d.chemin).getName() : d.paquet, x);
            i.action(() -> { d.choisi = !d.choisi; k.setChecked(d.choisi); if (d.reste() && (d.doute == null || d.doute.equals(Moteur.GARDE))) new Reglages(this).garde(d.cle(), !d.choisi); i.setStateDescription(d.choisi ? "coché" : "non coché"); }); i.setStateDescription(d.choisi ? "coché" : "non coché"); c.addView(i);
        }
    }

    static String nom(Context c, Moteur.Dechet d) { return d.vide ? d.chemin + " (dossier vide)" : d.installateur ? new File(d.chemin).getName() : d.paquet + " (" + ou(d) + ")"; }
    private static String ou(Moteur.Dechet d) { return "stockage".equals(d.racine) ? "racine du stockage" : "Android/" + d.racine; }
}
