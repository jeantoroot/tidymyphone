package perso.nettoyage;

import android.app.AlertDialog;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import java.util.Calendar;

/** Onglet Réglages. */
final class PageReglages {
    private static final int[] JOURS = {0, Rythme.EN_SEMAINE, Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY}, BATTERIES = {20, 30, 50, 70};
    private static final String[] NOMS = {"Peu importe", "En semaine", "Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche"};
    private final Accueil a; private final Reglages reg; private final Switch auto, charge, rappel; private final Ui.Ligne passage, jour, heure, batterie, branche, force, applis, rappeler, mesure; private final LinearLayout details, rappels;

    PageReglages(Accueil a, Reglages reg, LinearLayout l) {
        this.a = a; this.reg = reg; l.addView(Ui.entete(a, "Réglages"));
        auto = bascule(); charge = bascule(); rappel = bascule();
        Ui.section(a, l, "Nettoyage automatique"); LinearLayout c = Ui.carte(a); c.addView(passage = new Ui.Ligne(a, auto).badge(R.drawable.ic_nettoyer, R.color.canard).action(a::basculer)); c.addView(details = Ui.colonne(a)); c.addView(rappels = Ui.colonne(a)); l.addView(c);
        rappels.addView(Ui.trait(a)); rappels.addView(rappeler = new Ui.Ligne(a, rappel).badge(R.drawable.ic_cloche, R.color.bleu).action(() -> { reg.rappel(!reg.rappel()); Passage.programmer(a, reg); a.afficher(); }));
        rappels.addView(mesure = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_caches, R.color.violet).dire("Y ajouter la taille des caches", "Demande l'accès aux données d'utilisation").action(() -> a.startActivity(new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS))));
        ajouter(jour = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_jour, R.color.vert).action(this::choisirJour)); ajouter(heure = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_historique, R.color.bleu).action(this::choisirHeure));
        ajouter(batterie = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_batterie, R.color.ambre).action(this::choisirBatterie)); ajouter(branche = new Ui.Ligne(a, charge).badge(R.drawable.ic_charge, R.color.corail).action(() -> { reg.enCharge(!reg.enCharge()); Passage.programmer(a, reg); afficher(); }));
        Ui.section(a, l, "Ce qui est nettoyé"); c = Ui.carte(a); c.addView(force = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_reglages, R.color.violet).action(this::choisirForce)); c.addView(Ui.trait(a)); c.addView(applis = new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_protege, R.color.canard).action(() -> a.ouvrir(Applis.class))); l.addView(c);
        Ui.section(a, l, "Messages"); c = Ui.carte(a); l.addView(c);
        option(c, "fin", R.drawable.ic_coche, R.color.vert, "Fin de nettoyage en couleur", "L'accueil passe au vert avec le résultat"); c.addView(Ui.trait(a));
        option(c, "notifier", R.drawable.ic_cloche, R.color.bleu, "Notification du résultat", "Après chaque passage automatique"); c.addView(Ui.trait(a));
        option(c, "astuces", R.drawable.ic_astuce, R.color.ambre, "Astuces", "Un petit conseil en bas de l'accueil");
        Ui.section(a, l, "À propos"); c = Ui.carte(a); l.addView(c); c.addView(new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_aide, R.color.canard).dire("Aide", "Questions, visite guidée, donner l'appli à un proche").action(() -> a.ouvrir(Aide.class))); c.addView(Ui.trait(a));
        option(c, "maj", R.drawable.ic_maj, R.color.violet, "Prévenir des mises à jour", "Vérifie tous les trois jours. Seul usage d'Internet"); c.addView(Ui.trait(a));
        c.addView(new Ui.Ligne(a, Ui.chevron(a)).badge(R.drawable.ic_historique, R.color.bleu).dire("Chercher une mise à jour", "Maintenant").action(() -> a.ouvrir(Maj.class)));
        Ui.note(a, l, "Ne touche jamais aux comptes, aux connexions, aux messages ni aux photos. Rien de ce qu'il y a sur le téléphone n'est envoyé : Internet ne sert qu'aux mises à jour.");
        String v = ""; try { v = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; } catch (android.content.pm.PackageManager.NameNotFoundException e) { /* elle-même */ }
        Ui.note(a, l, "Version " + v + (v.startsWith("0.") ? " bêta" : ""));
    }

    private Switch bascule() { Switch s = Ui.teinter(new Switch(a)); s.setClickable(false); s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return s; }
    private void option(LinearLayout c, String nom, int image, int couleur, String t, String d) {
        Switch s = bascule(); s.setChecked(reg.option(nom)); Ui.Ligne i = new Ui.Ligne(a, s).badge(image, couleur).dire(t, d); i.setStateDescription(s.isChecked() ? "activé" : "désactivé");
        i.action(() -> { boolean v = !reg.option(nom); reg.option(nom, v); s.setChecked(v); i.setStateDescription(v ? "activé" : "désactivé"); if (nom.equals("maj")) Maj.programmer(a, reg); a.afficher(); }); c.addView(i);
    }
    private void ajouter(Ui.Ligne l) { details.addView(Ui.trait(a)); details.addView(l); }

    void afficher() {
        boolean oui = reg.auto(); auto.setChecked(oui); charge.setChecked(reg.enCharge()); details.setVisibility(oui ? View.VISIBLE : View.GONE); rappels.setVisibility(oui ? View.GONE : View.VISIBLE);
        boolean r = reg.rappel(); rappel.setChecked(r); rappeler.dire("Rappel tous les 15 jours", r ? "Prochain : " + new java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.FRENCH).format(new java.util.Date(reg.referenceRappel() + Rythme.RAPPEL * Rythme.JOUR)) : "Désactivé").setStateDescription(r ? "activé" : "désactivé"); mesure.setVisibility(r && !Passage.mesurePermise(a) ? View.VISIBLE : View.GONE);
        passage.dire("Une fois par semaine", !oui ? "Désactivé" : prochain()); passage.setStateDescription(oui ? "activé" : "désactivé"); branche.setStateDescription(reg.enCharge() ? "activé" : "désactivé");
        jour.dire("Jour", nomJour(reg.jour())); heure.dire("Heure", "À partir de " + reg.heure() + " h, dès que le téléphone est au repos");
        batterie.dire("Batterie minimum", reg.batterie() + " %. Sans importance s'il est branché"); branche.dire("Seulement pendant la charge", reg.enCharge() ? "Attend que le téléphone soit branché" : "Non : se fait aussi sur batterie");
        force.dire("Force du nettoyage", force(reg.garder())); int n = reg.ignorees().size();
        applis.dire("Applis ignorées", (n == 0 ? "" : Ui.nombre(n, "choisie", "choisies") + " à la main, ") + (n == 0 ? "Banques" : "banques") + ", messageries et autres applis sensibles d'office");
    }

    String prochain() {
        if (reg.dernier() == 0) return "Commencera après un premier nettoyage à la main";
        long m = System.currentTimeMillis(), t = reg.prochain(m); String r = reg.report();
        return (t <= m ? "Dès que le téléphone sera au repos" : "Prochain passage : " + Ui.date(t)) + (r.isEmpty() ? "" : "\n" + r);
    }

    private static String nomJour(int j) { for (int i = 0; i < JOURS.length; i++) if (JOURS[i] == j) return NOMS[i]; return NOMS[0]; }
    static String force(long g) { return g == 0 ? "Complet : vide tout ce qui peut l'être" : g == Calcul.GO ? "Normal : garde 1 Go de caches récents" : "Doux : garde 3 Go de caches récents"; }

    private interface Choisi { void fait(int i); }
    private void choisir(String titre, String[] l, int i, Choisi c) {
        new AlertDialog.Builder(a).setTitle(titre).setSingleChoiceItems(l, i, (d, n) -> { c.fait(n); d.dismiss(); a.afficher(); }).setNegativeButton("Annuler", null).show();
    }
    private static int rang(int[] l, int v) { for (int i = 0; i < l.length; i++) if (l[i] == v) return i; return -1; }

    private void choisirJour() { choisir("Jour", NOMS, rang(JOURS, reg.jour()), i -> reg.jour(JOURS[i])); }
    private void choisirHeure() { String[] l = new String[24]; for (int i = 0; i < 24; i++) l[i] = i + " h"; choisir("À partir de quelle heure ?", l, reg.heure(), reg::heure); }
    private void choisirBatterie() { String[] l = new String[BATTERIES.length]; for (int i = 0; i < l.length; i++) l[i] = BATTERIES[i] + " %"; choisir("Batterie minimum", l, rang(BATTERIES, reg.batterie()), i -> reg.batterie(BATTERIES[i])); }
    private void choisirForce() { long[] v = {3 * Calcul.GO, Calcul.GO, 0}; choisir("Force du nettoyage", new String[] {force(v[0]), force(v[1]), force(v[2])}, reg.garder() == 0 ? 2 : reg.garder() == Calcul.GO ? 1 : 0, i -> { reg.garder(v[i]); a.oublierResultat(); }); }
}
