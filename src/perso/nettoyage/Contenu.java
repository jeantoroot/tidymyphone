package perso.nettoyage;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import java.util.List;
import java.util.Map;

/** Ce qui se cache derrière le chiffre de l'accueil : par type, puis appli par appli. Les parts additionnées font ce chiffre. */
public class Contenu extends Activity {
    private LinearLayout l; private Reglages reg;

    @Override protected void onCreate(Bundle b) { super.onCreate(b); reg = new Reglages(this); l = Ui.page(this); }
    @Override protected void onResume() { super.onResume(); Moteur.Analyse a = Accueil.analyse; if (a == null) { finish(); return; } Ui.FOND.execute(() -> { for (Calcul.Cache c : a.caches) if (c.taille > Calcul.MO) Moteur.nom(this, c.paquets.get(0)); Ui.ECRAN.post(() -> { if (Ui.vivante(this)) montrer(a); }); }); }

    private void montrer(Moteur.Analyse a) {
        Ui.vider(l); Calcul.Plan p = a.plan(reg); Map<Calcul.Cache, Long> parts = Calcul.parts(a.caches, reg::ignoree, p); List<Moteur.Dechet> choisis = a.choisis();
        String[] dit = Calcul.annonce(a.sur(reg, p), p.liberer + a.tailleChoisie()); l.addView(Ui.titre(this, dit[0] + " " + dit[1]));
        Ui.section(this, l, "Caches des applis : " + Calcul.taille(p.liberer));
        Ui.note(this, l, "Des fichiers temporaires, que les applis recréent seules. Android efface les plus anciens d'abord : les parts ci-dessous sont estimées." + (parts.keySet().stream().allMatch(k -> k.prouve) ? "" : " « À confirmer » : cette appli n'a encore jamais été vidée ici, le premier nettoyage dira ce qu'Android accepte d'effacer."));
        LinearLayout c = Ui.carte(this); l.addView(c); long petits = 0; int n = 0;
        for (Map.Entry<Calcul.Cache, Long> e : parts.entrySet()) {
            Calcul.Cache k = e.getKey(); if (e.getValue() < Calcul.MO) { petits += e.getValue(); n++; continue; }
            ligne(c, k, "Environ " + Calcul.taille(e.getValue()) + " sur " + Calcul.taille(k.taille) + (k.prouve ? "" : ", à confirmer"));
        }
        if (n > 0) { if (c.getChildCount() > 0) c.addView(Ui.trait(this)); c.addView(new Ui.Ligne(this, null).badge(R.drawable.ic_appli, R.color.bleu).dire(Ui.nombre(n, "autre appli", "autres applis"), Calcul.taille(petits) + " en tout")); }
        if (parts.isEmpty()) c.addView(new Ui.Ligne(this, null).dire(a.cachesLus ? "Rien à vider" : "Mesure impossible", a.cachesLus ? "Ce qui reste est récent ou protégé." : ""));

        Ui.section(this, l, "Déchets cochés : " + Calcul.taille(a.tailleChoisie())); c = Ui.carte(this); l.addView(c);
        for (Moteur.Dechet d : choisis) { c.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_dechets, R.color.corail).dire(Dechets.nom(this, d), Calcul.taille(d.taille)).action(this::dechets)); c.addView(Ui.trait(this)); }
        int reste = a.dechets.size() - choisis.size(); c.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_dechets, R.color.corail).dire(choisis.isEmpty() ? "Rien de coché" : "Changer le choix", reste == 0 ? "Aucun autre déchet trouvé" : Ui.nombre(reste, "autre trouvé, non coché", "autres trouvés, non cochés")).action(this::dechets));

        long ignores = 0, fixes = 0; for (Calcul.Cache k : a.caches) if (k.paquets.stream().anyMatch(reg::ignoree)) ignores += k.taille; else fixes += k.fixe;
        long protege = p.limite == null ? 0 : p.retenu(), recents = Math.max(0, p.total - p.liberer - ignores - fixes - protege);
        Ui.section(this, l, "Caches qui restent : " + Calcul.taille(p.total - p.liberer)); Ui.note(this, l, "Touche une ligne pour savoir pourquoi."); c = Ui.carte(this); l.addView(c);
        reste(c, R.drawable.ic_historique, R.color.vert, "Caches récents", recents, () -> Ui.dire(this, "Caches récents", "Les derniers fichiers utilisés par les applis. Les garder leur évite de tout recharger. Pour en garder plus ou moins : Réglages, « Force du nettoyage »."));
        if (protege > 0) { String q = p.limite.paquets.get(0); reste(c, R.drawable.ic_protege, R.color.ambre, "Bloqués par " + Moteur.nom(this, q), protege, () -> new android.app.AlertDialog.Builder(this).setTitle("Bloqués par une appli ignorée").setMessage("Android vide les applis par niveau, sans qu'on puisse en choisir une seule. Pour ne pas toucher à " + Moteur.nom(this, q) + ", que tu as choisi d'ignorer ou qui l'est d'office, le nettoyage s'arrête plus tôt chez les autres.").setNegativeButton("Fermer", null).setPositiveButton("Voir cette appli", (d, w) -> Appli.ouvrir(this, q)).show()); }
        if (fixes > 0) reste(c, R.drawable.ic_caches, R.color.bleu, "Qu'Android ne vide pas", fixes, () -> Ui.dire(this, "Qu'Android ne vide pas", "Android les compte comme des caches, mais ne les a pas effacés quand on le lui a demandé. Ils ne sont donc plus dans le chiffre annoncé."));
        reste(c, R.drawable.ic_protege, R.color.canard, "Applis ignorées", ignores, () -> startActivity(new Intent(this, Applis.class)));
    }

    private void reste(LinearLayout c, int image, int couleur, String t, long v, Runnable r) { if (c.getChildCount() > 0) c.addView(Ui.trait(this)); c.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(image, couleur).dire(t, Calcul.taille(v)).action(r)); }

    private void ligne(LinearLayout c, Calcul.Cache k, String detail) {
        if (c.getChildCount() > 0) c.addView(Ui.trait(this)); String p = k.paquets.get(0);
        Ui.Ligne i = new Ui.Ligne(this, Ui.chevron(this)).dire(Moteur.nom(this, p), detail).action(() -> Appli.ouvrir(this, p)); Ui.icone(i.icone, p); c.addView(i);
    }
    private void dechets() { startActivity(new Intent(this, Dechets.class)); }
}
