package perso.nettoyage;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.LinearLayout;

/** Questions fréquentes, visite guidée, et envoi de l'appli à un proche. */
public class Aide extends Activity {
    private static final String[][] QUESTIONS = {
        {"C'est quoi, un cache ?", "Des images, des vidéos ou des pages gardées par une appli pour aller plus vite. Elle les recrée quand elle en a besoin. Les vider fait de la place, mais les applis concernées sont un peu plus lentes à leur prochaine ouverture."},
        {"Pourquoi la place gagnée diffère-t-elle du chiffre annoncé ?", "Android ne dit pas d'avance ce qu'il va effacer : le chiffre est une estimation. L'appli compare chaque nettoyage à ce qu'elle avait annoncé, et retient les caches qu'Android refuse de vider pour ne plus les compter."},
        {"Pourquoi y a-t-il encore à libérer le lendemain ?", "Les applis se servent de leurs caches tous les jours. Une soirée de vidéos ou de photos peut en recréer plusieurs centaines de Mo. C'est normal, et inutile de nettoyer chaque jour : une fois par semaine suffit."},
        {"Pourquoi ne pas tout vider ?", "Les caches récents rendent les applis rapides. Le réglage « Normal » en garde 1 Go. « Complet » vide tout ce qui peut l'être, « Doux » garde 3 Go."},
        {"À quoi sert d'ignorer une appli ?", "Son cache n'est pas touché. Mais Android vide les applis par niveau, sans qu'on puisse en choisir une seule : pour en protéger une, le nettoyage doit s'arrêter plus tôt chez les autres aussi. Ignore seulement celles qui comptent vraiment."},
        {"Est-ce que je risque d'être déconnecté ?", "Non. Les comptes, les connexions, les réglages et les données des applis ne sont jamais touchés."},
        {"Quand passe le nettoyage automatique ?", "Une fois par semaine, à partir du jour et de l'heure choisis, dès que l'écran est éteint et la batterie suffisante. Pas besoin de déverrouiller le téléphone. Il vide les caches et supprime les restes d'applis désinstallées. En cas d'échec, il réessaie toutes les heures, et te prévient avec la cause si ça ne passe toujours pas. L'économie d'énergie maximale peut le bloquer : il attend alors sa fin."},
        {"Que deviennent les restes d'applis désinstallées ?", "Ils sont supprimés pour de bon, par le nettoyage automatique ou avec « Nettoyer maintenant ». Ceux qui semblent contenir des photos, des documents, des notes ou des sauvegardes de jeu attendent ton choix dans « Déchets », comme ceux des messageries. L'historique garde la liste de ce qui est parti."},
        {"C'est quoi, une appli archivée ?", "Android a retiré l'appli mais gardé ses données, pour pouvoir la remettre. L'écran « Applis oubliées » les montre, avec celles que tu n'as pas ouvertes depuis trois mois. Tu choisis lesquelles désinstaller, après avoir sauvegardé ce qui compte."},
        {"Shizuku est arrêté, que faire ?", "Active le Wi-Fi, ouvre Shizuku et touche « Démarrer ». Si « Débogage sans fil » est coupé, réactive-le dans les options pour les développeurs. Android 12 peut redemander cette autorisation après chaque redémarrage. À partir d'Android 13, Shizuku peut repartir seul après un redémarrage : la visite guidée propose ce réglage."},
        {"Où vont les doublons ?", "À la corbeille pendant 30 jours. Tu peux les remettre en place depuis l'écran Doublons. Ensuite, Android les efface."},
        {"Mes données partent-elles quelque part ?", "Non. L'appli ne va sur Internet que pour savoir si une nouvelle version existe et la télécharger, sur GitHub. Elle n'envoie rien de ton téléphone, et cette vérification se coupe dans les réglages."}
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); LinearLayout l = Ui.page(this); l.addView(Ui.titre(this, "Aide")); LinearLayout c = Ui.carte(this); l.addView(c);
        c.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_nettoyer, R.color.canard).dire("Revoir la visite guidée", "Le principe et la mise en route de Shizuku").action(() -> startActivity(new Intent(this, Visite.class)))); c.addView(Ui.trait(this));
        c.addView(new Ui.Ligne(this, Ui.chevron(this)).badge(R.drawable.ic_partage, R.color.violet).dire("Donner l'appli à un proche", "Envoie le fichier d'installation").action(this::partager));
        Ui.section(this, l, "Questions fréquentes"); c = Ui.carte(this); l.addView(c);
        for (String[] q : QUESTIONS) {
            if (c.getChildCount() > 0) c.addView(Ui.trait(this)); Ui.Ligne i = new Ui.Ligne(this, Ui.chevron(this)).dire(q[0], ""); i.setStateDescription("replié"); android.view.View f = i.getChildAt(i.getChildCount() - 1);
            i.action(() -> { boolean ouvert = i.detail.getVisibility() == android.view.View.VISIBLE; i.dire(q[0], ouvert ? "" : q[1]); f.animate().rotation(ouvert ? 0 : 90).setDuration(150); i.setStateDescription(ouvert ? "replié" : "déplié"); }); c.addView(i);
        }
    }

    private void partager() {
        new android.app.AlertDialog.Builder(this).setTitle("Donner l'appli à un proche").setMessage("Il lui faut Android 12 ou plus récent. Il ouvre le fichier reçu, autorise l'installation depuis cette source, puis suit la visite guidée.\n\nAndroid peut l'avertir que l'appli ne vient pas du Play Store : c'est normal. Ensuite, l'appli le préviendra elle-même des nouvelles versions.")
            .setNegativeButton("Annuler", null).setPositiveButton("Choisir comment l'envoyer", (d, w) -> {
                Uri u = Lecture.appli(this); Intent i = new Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri("", u)); startActivity(Intent.createChooser(i, "Envoyer TidyMyPhone"));
            }).show();
    }
}
