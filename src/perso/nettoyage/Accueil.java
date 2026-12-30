package perso.nettoyage;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.List;
import org.json.JSONObject;
import rikka.shizuku.Shizuku;

/** Écran principal : ce qu'il y a à libérer, le bouton, et les réglages. */
public class Accueil extends Activity {
    static Moteur.Analyse analyse;              // partagée avec les autres écrans, jamais enregistrée
    private static boolean travail; private static String etape = "", echec, resultat; private static long fin;
    private static Accueil visible;
    static List<Moteur.Dechet> aSupprimer;      // confirmé dans l'écran Déchets, à effacer sans toucher aux caches

    private Reglages reg; private LinearLayout avis, chiffre, pageHistorique, barre; private View zone; private LinearLayout haut, astuce; private boolean vert; private Anneau anneau; private TextView grand, sous, detail, voir; private Button nettoyer, revoir;
    private Ui.Ligne caches, dechets, passage; private PageReglages reglages; private final View[] pages = new View[3]; private int onglet;
    private final Shizuku.OnRequestPermissionResultListener reponse = (code, r) -> { afficher(); if (r == PackageManager.PERMISSION_GRANTED) analyser(); };
    private final Shizuku.OnBinderReceivedListener arrive = () -> { afficher(); if (analyse == null) analyser(); };
    private final Shizuku.OnBinderDeadListener parti = this::afficher;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); reg = new Reglages(this); Passage.canal(this); Passage.programmer(this, reg);
        LinearLayout racine = Ui.racine(this), l = Ui.colonne(this), r = Ui.colonne(this); pageHistorique = Ui.colonne(this); FrameLayout cadre = new FrameLayout(this);
        pages[0] = Ui.defilant(this, l); pages[1] = Ui.defilant(this, pageHistorique); pages[2] = Ui.defilant(this, r); for (View p : pages) cadre.addView(p, new FrameLayout.LayoutParams(-1, -1));
        racine.addView(cadre, new LinearLayout.LayoutParams(-1, 0, 1)); racine.addView(barre = barre()); pageNettoyer(l); reglages = new PageReglages(this, reg, r);
        setContentView(racine); montrer(b == null ? 0 : b.getInt("onglet"));
        if (android.os.Build.VERSION.SDK_INT >= 33) retour = new Retour();
        Maj.programmer(this, reg);
        if (b == null && (getIntent().hasExtra("visite") || reg.visite())) startActivity(new Intent(this, Visite.class).putExtra("page", getIntent().getIntExtra("visite", 0)));
        Shizuku.addRequestPermissionResultListener(reponse); Shizuku.addBinderReceivedListenerSticky(arrive); Shizuku.addBinderDeadListener(parti);
    }

    private void pageNettoyer(LinearLayout l) {
        l.addView(Ui.entete(this, "TidyMyPhone"));
        avis = Ui.carte(this); avis.setBackground(Ui.forme(this, R.color.alerte_fond, 24)); avis.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 16)); l.addView(avis);

        haut = Ui.bandeau(this); FrameLayout rond = new FrameLayout(this); anneau = new Anneau(this); rond.addView(anneau, new FrameLayout.LayoutParams(-1, -1));
        chiffre = Ui.colonne(this); chiffre.setGravity(Gravity.CENTER); chiffre.setPadding(Ui.dp(this, 30), 0, Ui.dp(this, 30), 0);
        grand = Ui.gros(this, "", 36); grand.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); sous = Ui.centre(this, "", 15, R.color.blanc_doux); voir = Ui.centre(this, "", 14, R.color.rayon); voir.setPadding(0, Ui.dp(this, 8), 0, 0);
        chiffre.addView(grand); chiffre.addView(sous); chiffre.addView(voir); rond.addView(chiffre, new FrameLayout.LayoutParams(-1, -1)); rond.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), null, Ui.forme(this, R.color.blanc, 116))); rond.setOnClickListener(v -> voirDetail()); zone = rond;
        haut.addView(rond, new LinearLayout.LayoutParams(Ui.dp(this, 232), Ui.dp(this, 232)));
        detail = Ui.centre(this, "", 15, R.color.blanc_doux); detail.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 18)); haut.addView(detail, new LinearLayout.LayoutParams(-1, -2));
        nettoyer = Ui.boutonClair(this, "Nettoyer maintenant", true, () -> { if (resultat != null) { resultat = null; afficher(); } else confirmer(); }); revoir = Ui.boutonClair(this, "Refaire l'analyse", false, this::analyser);
        haut.addView(nettoyer, new LinearLayout.LayoutParams(-1, -2)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = Ui.dp(this, 4); haut.addView(revoir, p); l.addView(haut);

        LinearLayout quoi = Ui.carte(this);
        quoi.addView(caches = new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_caches, R.color.bleu).action(() -> ouvrir(analyse == null ? Applis.class : Contenu.class))); quoi.addView(Ui.trait(this));
        quoi.addView(dechets = new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_dechets, R.color.corail).action(() -> ouvrir(Dechets.class))); quoi.addView(Ui.trait(this));
        quoi.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_copies, R.color.violet).dire("Doublons", "Fichiers identiques enregistrés plusieurs fois").action(() -> { if (Pont.etat(this) == Pont.Etat.PRET) ouvrir(Doublons.class); })); quoi.addView(Ui.trait(this));
        quoi.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_appli, R.color.ambre).dire("Applis oubliées", "Archivées, ou pas ouvertes depuis " + Oubli.MOIS + " mois").action(() -> { if (Pont.etat(this) == Pont.Etat.PRET) ouvrir(Oubliees.class); })); l.addView(quoi);
        LinearLayout suite = Ui.carte(this); suite.addView(passage = new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_jour, R.color.vert).action(() -> montrer(2))); l.addView(suite);
        astuce = Ui.carte(this); astuce.addView(new Ui.Ligne(this, null).badge(R.drawable.ic_astuce, R.color.ambre).dire("Le savais-tu ?", ASTUCES[(int) (System.currentTimeMillis() / Regles.JOUR % ASTUCES.length)])); l.addView(astuce);
    }

    /** Le chiffre se lit en grand ; une phrase, en plus petit pour tenir dans le cercle. */
    private void dire(String g, String s, String d) { grand.setTextSize(g.length() > 8 ? 23 : 38); grand.setText(g); sous.setText(s); sous.setVisibility(s.isEmpty() ? View.GONE : View.VISIBLE); detail.setText(d); }

    private static final String[] ASTUCES = {"Touche le grand cercle pour voir ce qui partirait, appli par appli.", "Inutile de nettoyer chaque jour : les caches rendent les applis plus rapides.", "Dans l'historique, touche un passage pour voir quelles applis ont été allégées.", "Moins tu ignores d'applis, plus le nettoyage libère de place.",
        "Les doublons vont d'abord à la corbeille : tu as 30 jours pour les remettre.", "Le jour, l'heure et la batterie minimum du passage automatique se choisissent dans les réglages.", "Une question ? Touche « ? » en haut de l'écran."};

    /** Bandeau vert le temps du résultat, puis retour à la couleur habituelle. */
    private void colorer(boolean oui) {
        if (vert == oui) return; vert = oui; android.graphics.drawable.TransitionDrawable t = new android.graphics.drawable.TransitionDrawable(new android.graphics.drawable.Drawable[] {oui ? Ui.degrade(this, R.color.haut_debut, R.color.haut_fin) : Ui.degrade(this, R.color.fini_debut, R.color.fini_fin), oui ? Ui.degrade(this, R.color.fini_debut, R.color.fini_fin) : Ui.degrade(this, R.color.haut_debut, R.color.haut_fin)});
        haut.setBackground(t); t.startTransition(600);
    }

    // ---- Onglets ----

    private LinearLayout barre() {
        LinearLayout b = new LinearLayout(this); b.setBackgroundColor(getColor(R.color.carte)); String[] noms = {"Nettoyer", "Historique", "Réglages"}; int[] icones = {R.drawable.ic_nettoyer, R.drawable.ic_historique, R.drawable.ic_reglages};
        for (int i = 0; i < 3; i++) {
            LinearLayout o = Ui.colonne(this); o.setGravity(Gravity.CENTER); o.setMinimumHeight(Ui.dp(this, 68)); o.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8)); Ui.touchable(o);
            ImageView v = new ImageView(this); v.setImageResource(icones[i]); v.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 4)); o.addView(v, new LinearLayout.LayoutParams(Ui.dp(this, 60), Ui.dp(this, 32)));
            TextView t = Ui.centre(this, noms[i], 13, R.color.texte); t.setPadding(0, Ui.dp(this, 2), 0, 0); o.addView(t); int n = i; o.setOnClickListener(x -> montrer(n)); b.addView(o, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return b;
    }

    private void montrer(int n) {
        onglet = n;
        for (int i = 0; i < 3; i++) {
            pages[i].setVisibility(i == n ? View.VISIBLE : View.GONE); LinearLayout o = (LinearLayout) barre.getChildAt(i); ImageView v = (ImageView) o.getChildAt(0); boolean oui = i == n; o.setSelected(oui);
            v.setBackground(oui ? Ui.forme(this, R.color.accent, 16) : null); v.setColorFilter(getColor(oui ? R.color.sur_accent : R.color.discret)); ((TextView) o.getChildAt(1)).setTextColor(getColor(oui ? R.color.texte : R.color.discret));
        }
        if (retour != null) retour.suivre(n != 0); afficher();
    }

    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("onglet", onglet); }

    /** Depuis un autre onglet, « retour » ramène au premier. */
    private Retour retour;
    private final class Retour {
        private final android.window.OnBackInvokedCallback geste = () -> montrer(0); private boolean pose;
        Retour() { suivre(onglet != 0); }
        void suivre(boolean oui) { if (oui == pose) return; pose = oui; if (oui) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0, geste); else getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback(geste); }
    }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { if (onglet != 0) montrer(0); else super.onBackPressed(); }      // Android 12

    private void voirDetail() {
        if (travail || analyse == null) return; JSONObject o = resultat == null ? null : reg.historique().optJSONObject(0);
        if (o != null) Detail.ouvrir(this, o.optLong("date")); else ouvrir(Contenu.class);
    }
    void oublierResultat() { resultat = null; }

    @Override protected void onDestroy() { Shizuku.removeRequestPermissionResultListener(reponse); Shizuku.removeBinderReceivedListener(arrive); Shizuku.removeBinderDeadListener(parti); if (visible == this) visible = null; super.onDestroy(); }

    @Override protected void onResume() {
        super.onResume(); visible = this; if (System.currentTimeMillis() - fin > 2 * 60_000) resultat = null; afficher();
        List<Moteur.Dechet> l = aSupprimer; aSupprimer = null; if (l != null && analyse != null && !travail) { montrer(0); nettoyer(analyse, l, false); return; }
        if (Pont.etat(this) == Pont.Etat.PRET && (analyse == null || System.currentTimeMillis() - analyse.date > 15 * 60_000)) analyser();
    }

    void ouvrir(Class<?> k) { if (!travail) startActivity(new Intent(this, k)); }

    void afficher() {
        if (!Ui.vivante(this)) return; if (onglet == 1) Historique.remplir(this, reg, pageHistorique); reglages.afficher();
        Pont.Etat e = Pont.etat(this); avis(e); boolean pret = e == Pont.Etat.PRET;
        nettoyer.setVisibility(travail ? View.INVISIBLE : View.VISIBLE); boolean fini = !travail && echec == null && resultat != null; revoir.setVisibility(travail || !pret || fini ? View.INVISIBLE : View.VISIBLE); colorer(fini); nettoyer.setText(fini ? "Terminé" : "Nettoyer maintenant"); astuce.setVisibility(reg.option("astuces") ? View.VISIBLE : View.GONE);
        if (travail) anneau.tourner(); else anneau.montrer(fini ? 1 : analyse == null || analyse.capacite <= 0 ? 0 : 1 - (float) analyse.libre / analyse.capacite);
        Calcul.Plan plan = analyse == null ? null : analyse.plan(reg); long total = plan == null ? 0 : plan.liberer + analyse.tailleChoisie(); boolean faire = plan != null && (plan.liberer > 0 || !analyse.choisis().isEmpty());
        nettoyer.setEnabled(fini || pret && (faire || plan != null && analyse.cachesLus && reg.auto() && reg.dernier() == 0));      // premier passage à valider, même sans rien à vider
        long d = reg.dernier(); String fois = d == 0 ? "Aucun nettoyage pour l'instant" : "Dernier nettoyage " + Ui.date(d);
        if (travail) { dire(etape, "", "Quelques instants, je m'en occupe."); }
        else if (echec != null) { dire("Ça n'a pas marché", "", echec); }
        else if (resultat != null) { dire(resultat.replace(" libérés", ""), resultat.endsWith(" libérés") ? "libérés" : "", "C'est fait !" + (plan == null ? "" : " " + (faire ? "Il reste au plus " + Calcul.taille(total) + " à libérer." : "Tout est propre maintenant.") + "\n" + Calcul.taille(analyse.libre) + " libres sur " + Calcul.taille(analyse.capacite))); }
        else if (plan == null) { dire(pret ? "Prêt" : "En attente", "", fois); }
        else { String[] dit = Calcul.annonce(analyse.sur(reg, plan), total); dire(faire ? dit[0] : "Tout est propre", faire ? dit[1] : "", (faire ? "Un petit coup de propre ?" : "Rien à faire pour le moment.") + "\n" + fois + "\n" + Calcul.taille(analyse.libre) + " libres sur " + Calcul.taille(analyse.capacite)); }

        if (plan == null) { caches.dire("Caches des applis", "Fichiers temporaires que les applis recréent seules"); dechets.dire("Déchets", "Restes d'applis supprimées, installateurs inutiles"); }
        else {
            String limite = plan.limite == null ? "" : "\n" + Calcul.taille(plan.retenu()) + " laissés pour ne pas toucher à " + Moteur.nom(this, plan.limite.paquets.get(0));
            caches.dire("Caches des applis", !analyse.cachesLus ? "Mesure impossible" : Calcul.taille(plan.total) + " en tout, " + "au plus " + Calcul.taille(plan.liberer) + " à libérer" + limite);
            int n = analyse.dechets.size(), c = analyse.choisis().size();
            dechets.dire("Déchets", n == 0 ? "Rien trouvé" : Ui.nombre(n, "trouvé", "trouvés") + ", " + Ui.nombre(c, "choisi", "choisis") + " (" + Calcul.taille(analyse.tailleChoisie()) + ")");
        }
        boolean lien = !travail && echec == null && analyse != null; voir.setVisibility(lien ? View.VISIBLE : View.GONE); voir.setText(resultat != null ? "Ce qui a été fait ›" : "Voir le détail ›"); zone.setClickable(lien);
        passage.dire("Nettoyage automatique", reg.auto() ? reglages.prochain() : reg.rappel() ? "Désactivé, avec un rappel tous les 15 jours" : "Désactivé");
    }

    private void avis(Pont.Etat e) {
        Ui.vider(avis); avis.setVisibility(e == Pont.Etat.PRET && (analyse == null || analyse.erreurs.isEmpty()) ? View.GONE : View.VISIBLE);
        String t; Button b = null, c = null;
        switch (e) {
            case ABSENT: t = "Shizuku n'est pas installé. Il donne à cette appli le droit de vider les caches."; b = Ui.bouton(this, "Me guider", false, () -> startActivity(new Intent(this, Visite.class).putExtra("page", 2))); break;
            case ARRETE: t = android.os.Build.VERSION.SDK_INT >= 33 && Visite.relanceSeul(this) ? "Shizuku est arrêté. Il repart seul après un redémarrage, quand le téléphone est en Wi-Fi. Sinon, ouvre-le et touche « Démarrer »." : "Shizuku est arrêté. Active le Wi-Fi et le débogage sans fil, ouvre Shizuku et touche « Démarrer », puis reviens ici."; b = Ui.bouton(this, "Ouvrir Shizuku", false, this::ouvrirShizuku); c = Ui.bouton(this, "Réessayer", false, this::relancer); break;
            case A_AUTORISER: t = "Il manque l'accord de Shizuku, à donner une seule fois."; b = Ui.bouton(this, "Autoriser", false, () -> Shizuku.requestPermission(1)); break;
            case REFUSE: t = "L'accès a été refusé dans Shizuku. Il se redonne dans sa liste des applications autorisées."; b = Ui.bouton(this, "Ouvrir Shizuku", false, this::ouvrirShizuku); break;
            default: t = analyse == null ? "" : "Analyse incomplète, rien n'a été choisi dans ce qui manque.\n" + String.join("\n", analyse.erreurs);
        }
        avis.addView(Ui.texte(this, t, 15, R.color.alerte_texte)); if (b != null) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.topMargin = Ui.dp(this, 12); avis.addView(b, p); if (c != null) avis.addView(c, p); }
    }

    /** Shizuku ne se présente qu'aux applis qui démarrent : après l'avoir relancé, il faut repartir de zéro. */
    private void relancer() { if (!travail) repartir(this, -1); }
    static void repartir(Activity a, int page) { Intent i = Intent.makeRestartActivityTask(new android.content.ComponentName(a, Accueil.class)); if (page >= 0) i.putExtra("visite", page); a.startActivity(i); Runtime.getRuntime().exit(0); }

    private void ouvrirShizuku() { Intent i = getPackageManager().getLaunchIntentForPackage(Pont.SHIZUKU); if (i != null) startActivity(i); }

    // ---- Travail, hors de l'écran ; survit à une rotation ----

    private interface Tache { void faire() throws Exception; }
    private void lancer(String quoi, Tache t) {
        if (travail) return;
        travail = true; etape = quoi; echec = null; afficher();
        Ui.FOND.execute(() -> {
            String x = null; try { t.faire(); } catch (Exception e) { x = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage(); android.util.Log.w("Nettoyage", quoi, e); }
            String y = x; Ui.ECRAN.post(() -> { travail = false; echec = y; if (visible != null) visible.afficher(); });
        });
    }

    private void analyser() { android.content.Context c = getApplicationContext(); if (Pont.etat(this) == Pont.Etat.PRET) { resultat = null; lancer("Analyse", () -> analyse = Moteur.analyser(c)); } }

    private void confirmer() {
        Moteur.Analyse a = analyse; if (a == null) return;
        Calcul.Plan p = a.plan(reg); List<Moteur.Dechet> l = a.choisis(); StringBuilder m = new StringBuilder();
        if (p.liberer > 0) m.append("Caches : ").append(a.sur(reg, p) - a.tailleChoisie() >= p.liberer * 0.85 ? "environ " : "au plus ").append(Calcul.taille(p.liberer)).append(", les plus anciens d'abord. Certaines applis seront un peu plus lentes à leur prochaine ouverture.\n\n");
        if (!l.isEmpty()) { m.append("Effacés définitivement (").append(Calcul.taille(a.tailleChoisie())).append(") :\n"); for (int i = 0; i < l.size() && i < 12; i++) m.append("• ").append(Dechets.nom(this, l.get(i))).append('\n'); if (l.size() > 12) m.append("et ").append(l.size() - 12).append(" autres\n"); }
        if (m.length() == 0) m.append("Il n'y a rien à vider aujourd'hui. Valider ce premier passage met en route le nettoyage automatique.");
        new AlertDialog.Builder(this).setTitle("Nettoyer maintenant ?").setMessage(m.toString().trim()).setNegativeButton("Annuler", null).setPositiveButton("Nettoyer", (d, w) -> nettoyer(a, l, true)).show();
    }

    private void nettoyer(Moteur.Analyse a, List<Moteur.Dechet> l, boolean vider) {
        android.content.Context c = getApplicationContext();
        lancer(vider ? "Nettoyage" : "Suppression", () -> {
            Moteur.Bilan b = Moteur.nettoyer(c, a, l, false, vider); resultat = vider || b.total() > 0 ? Calcul.taille(b.total()) + " libérés" : "C'est fait"; analyse = null; fin = System.currentTimeMillis(); Ui.ECRAN.post(() -> { etape = "Vérification"; if (visible != null) visible.afficher(); });
            // Le nettoyage est fait : une mesure manquée ensuite n'est pas un échec
            try { analyse = Moteur.analyser(c); } catch (java.io.IOException e) { android.util.Log.w("Nettoyage", "mesure après nettoyage", e); }
            String dit = resultat; if (!reg.option("fin")) resultat = null; Ui.ECRAN.post(() -> android.widget.Toast.makeText(c, dit, android.widget.Toast.LENGTH_LONG).show());
            if (!b.remarques.isEmpty()) Ui.ECRAN.post(() -> { if (visible != null) Ui.dire(visible, "À savoir", String.join("\n", b.remarques)); });
        });
    }

    // ---- Réglages ----

    void basculer() {
        boolean v = !reg.auto(); reg.auto(v); Passage.programmer(this, reg); afficher();
        if (v && android.os.Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 2);
    }
}
