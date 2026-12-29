package perso.nettoyage;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import rikka.shizuku.Shizuku;

/** Visite guidée du premier lancement : ce que fait l'appli, puis la mise en route de Shizuku depuis le téléphone, sans ordinateur. */
public class Visite extends Activity {
    private static final int PAGES = 6;
    private int page; private LinearLayout l;
    private final Shizuku.OnRequestPermissionResultListener reponse = (code, r) -> montrer(); private final Shizuku.OnBinderReceivedListener arrive = this::montrer;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); page = b != null ? b.getInt("page") : getIntent().getIntExtra("page", 0); l = Ui.page(this);
        Shizuku.addRequestPermissionResultListener(reponse); Shizuku.addBinderReceivedListenerSticky(arrive);
    }
    @Override protected void onDestroy() { Shizuku.removeRequestPermissionResultListener(reponse); Shizuku.removeBinderReceivedListener(arrive); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("page", page); }
    @Override protected void onResume() { super.onResume(); montrer(); }

    private void montrer() {
        if (!Ui.vivante(this)) return; Ui.vider(l); Pont.Etat e = Pont.etat(this); boolean installe = e != Pont.Etat.ABSENT, demarre = installe && e != Pont.Etat.ARRETE;
        switch (page) {
            case 0: haut(R.drawable.ic_nettoyer, "Bienvenue", "TidyMyPhone fait de la place sur ton téléphone, à la main ou tout seul une fois par semaine.");
                point(R.drawable.ic_caches, R.color.bleu, "Les caches", "Des fichiers temporaires, que les applis recréent quand elles en ont besoin."); point(R.drawable.ic_dechets, R.color.corail, "Les déchets", "Restes d'applis supprimées, installateurs inutiles, dossiers vides."); point(R.drawable.ic_copies, R.color.violet, "Les doublons", "Les fichiers identiques. Il en reste toujours un, et tu as 30 jours pour changer d'avis."); break;
            case 1: haut(R.drawable.ic_protege, "Rien d'important ne part", "L'appli ne touche jamais à tes comptes, tes connexions, tes messages ni tes données.");
                point(R.drawable.ic_protege, R.color.canard, "Applis sensibles ignorées", "Banques, santé, mots de passe et messageries comme WhatsApp sont laissées tranquilles. Tu peux en ajouter."); point(R.drawable.ic_reglages, R.color.violet, "Rien n'est envoyé", "Ni publicité ni statistiques. Internet ne sert qu'à te prévenir des nouvelles versions."); point(R.drawable.ic_jour, R.color.vert, "Tu gardes la main", "L'automatique ne commence qu'après un premier nettoyage lancé par toi."); break;
            case 2: haut(R.drawable.ic_appli, "Installer Shizuku", "Android interdit à une appli de vider les caches des autres. Shizuku, une appli gratuite et libre, lui en donne le droit.");
                etat(installe, "Shizuku est installé", "Shizuku n'est pas encore installé"); if (!installe) { bouton("Installer depuis le Play Store", false, () -> ouvrir(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + Pont.SHIZUKU)), "Cherche « Shizuku » dans le Play Store.")); } break;
            case 3: haut(R.drawable.ic_charge, "Démarrer Shizuku", "À faire une fois, avec le Wi-Fi activé. Compte cinq minutes.");
                etat(demarre, "Shizuku est démarré", "Shizuku n'est pas encore démarré");
                if (!demarre) {
                    etape(1, "Débloquer les options pour les développeurs", "Paramètres, À propos du téléphone, puis touche sept fois « Numéro de version ». Sur Samsung, il est dans « Informations sur le logiciel ».");
                    etape(2, "Lancer l'association", "Dans Shizuku, touche « Association ». Accepte ses notifications, puis touche « Options pour les développeurs ».");
                    etape(3, "Afficher le code", "Active « Débogage sans fil », ouvre cette ligne, puis touche « Associer l'appareil avec un code d'association ». Laisse le code affiché.");
                    etape(4, "Donner le code à Shizuku", "Tire le volet des notifications, déplie celle de Shizuku et tape les six chiffres.");
                    etape(5, "Démarrer", "Reviens dans Shizuku et touche « Démarrer ». Puis reviens ici.");
                    if (installe) bouton("Ouvrir Shizuku", false, () -> { Intent i = getPackageManager().getLaunchIntentForPackage(Pont.SHIZUKU); if (i != null) startActivity(i); }); bouton("C'est fait, vérifier", false, () -> Accueil.repartir(this, page));
                }
                break;
            case 4: haut(R.drawable.ic_coche, "Donner l'accord", "Shizuku te demande si TidyMyPhone a le droit de se servir de lui.");
                etat(e == Pont.Etat.PRET, "TidyMyPhone est autorisé", !demarre ? "Il faut d'abord démarrer Shizuku" : e == Pont.Etat.REFUSE ? "Refusé. Ouvre Shizuku, « applications autorisées », et active TidyMyPhone" : "Accord pas encore donné");
                if (e == Pont.Etat.A_AUTORISER) bouton("Autoriser", false, () -> Shizuku.requestPermission(1));
                if (e == Pont.Etat.PRET) {
                    Ui.section(this, l, "Pour qu'il travaille seul"); boolean libre = getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
                    etat(libre, "Android le laisse travailler en veille", "Android peut le bloquer en veille"); if (!libre) bouton("Le laisser travailler en veille", false, () -> ouvrir(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())), "Réglage introuvable sur ce téléphone."));
                    if (Build.VERSION.SDK_INT < 33) Ui.note(this, l, "Sur cette version d'Android, Shizuku s'arrête quand le téléphone redémarre. Une notification te le dira : il suffira d'ouvrir Shizuku et de toucher « Démarrer »."); else {
                        boolean seul = relanceSeul(this); etat(seul, "Shizuku repart seul après un redémarrage, en Wi-Fi", "Shizuku ne repart pas seul après un redémarrage");
                        if (!seul) bouton("Le faire repartir seul", false, () -> { Context c = getApplicationContext(); Ui.FOND.execute(() -> { try { Pont.appeler(c, INettoyeur::relance); } catch (Exception x) { android.util.Log.w("Nettoyage", "relance", x); } Ui.ECRAN.post(() -> { if (!relanceSeul(c)) Ui.dire(this, "Pas possible ici", "Ce téléphone le refuse. Après un redémarrage, ouvre Shizuku et touche « Démarrer »."); montrer(); }); }); });
                    }
                }
                break;
            default: haut(R.drawable.ic_coche, e == Pont.Etat.PRET ? "Tout est prêt" : "Presque prêt", e == Pont.Etat.PRET ? "Touche « Nettoyer maintenant » une première fois. Ensuite, l'automatique peut prendre le relais." : "Tu peux regarder l'appli, mais elle ne nettoiera rien sans Shizuku. L'accueil te dira ce qui manque.");
                point(R.drawable.ic_nettoyer, R.color.canard, "Nettoyer", "Touche le grand cercle pour voir ce qui partirait."); point(R.drawable.ic_historique, R.color.bleu, "Historique", "Ce qui a été fait, quand, et la place gagnée."); point(R.drawable.ic_reglages, R.color.violet, "Réglages", "Le jour, l'heure et les applis à ignorer."); point(R.drawable.ic_aide, R.color.vert, "Aide", "Le « ? » en haut de chaque onglet.");
        }
        LinearLayout bas = new LinearLayout(this); bas.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), 0); boolean fin = page == PAGES - 1;
        bas.addView(Ui.bouton(this, page == 0 ? "Passer" : "Retour", false, () -> { if (page == 0) finir(); else { page--; montrer(); } }), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1); p.setMarginStart(Ui.dp(this, 8)); bas.addView(Ui.bouton(this, fin ? "Commencer" : "Suivant", true, () -> { if (fin) finir(); else { page++; montrer(); } }), p); l.addView(bas);
        TextView n = Ui.centre(this, page + 1 + " sur " + PAGES, 13, R.color.discret); n.setPadding(0, Ui.dp(this, 12), 0, 0); l.addView(n); ((View) l.getParent()).scrollTo(0, 0);
    }

    static boolean relanceSeul(Context c) { return c.getPackageManager().checkPermission("android.permission.WRITE_SECURE_SETTINGS", Pont.SHIZUKU) == PackageManager.PERMISSION_GRANTED; }

    private void finir() { new Reglages(this).visiteFaite(); finish(); }
    private void ouvrir(Intent i, String sinon) { try { startActivity(i); } catch (ActivityNotFoundException e) { Ui.dire(this, "Impossible d'ouvrir", sinon); } }

    private void haut(int image, String titre, String texte) {
        View espace = new View(this); l.addView(espace, new LinearLayout.LayoutParams(1, Ui.dp(this, 16))); LinearLayout h = Ui.bandeau(this); ImageView i = new ImageView(this); i.setImageResource(image); i.setColorFilter(getColor(R.color.rayon)); h.addView(i, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        TextView t = Ui.gros(this, titre, 26); t.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 8)); t.setAccessibilityHeading(true); h.addView(t); h.addView(Ui.centre(this, texte, 16, R.color.blanc_doux)); l.addView(h);
    }
    private void point(int image, int couleur, String t, String d) { LinearLayout c = Ui.carte(this); c.addView(new Ui.Ligne(this, null).badge(image, couleur).dire(t, d)); l.addView(c); }
    private void etat(boolean oui, String fait, String manque) { point(oui ? R.drawable.ic_coche : R.drawable.ic_charge, oui ? R.color.vert : R.color.ambre, oui ? fait : manque, ""); }
    private void etape(int n, String t, String d) { LinearLayout c = Ui.carte(this); c.addView(new Ui.Ligne(this, null).dire(n + ". " + t, d)); l.addView(c); }
    private void bouton(String t, boolean fort, Runnable r) { Button b = Ui.bouton(this, t, fort, r); if (!fort) b.setBackground(Ui.forme(this, R.color.carte, 26)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 12)); p.gravity = Gravity.CENTER; l.addView(b, p); }
}
