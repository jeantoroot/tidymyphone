package perso.nettoyage;

import java.util.List;

/** Suggestion pour chaque fichier d'installation. Elle ne coche jamais rien : le choix reste à la main. */
final class Conseil {
    private Conseil() {}

    static final int GARDER = 0, VOIR = 1, PARTIR = 2;
    static final long ABSENTE = -1;

    /** Un fichier d'installation, et ce que le téléphone sait de son appli. */
    static final class Fichier {
        final String paquet; final long version;
        long installee = ABSENTE;       // version de la même appli sur le téléphone
        long morphe = ABSENTE;          // version de l'appli modifiée par Morphe à partir de celle-ci
        Fichier(String paquet, long version) { this.paquet = paquet; this.version = version; }
    }

    static final class Avis { final int sens; final String raison; Avis(int sens, String raison) { this.sens = sens; this.raison = raison; } }

    /** L'appli modifiée porte un autre nom : com.google.android.youtube devient app.morphe.android.youtube. */
    static String modifiee(String paquet) { return paquet.startsWith("com.google.android.") ? "app.morphe.android." + paquet.substring(19) : null; }

    static String origine(String paquet) {
        return paquet.startsWith("app.morphe.android.") && !paquet.equals("app.morphe.android.gms") ? "com.google.android." + paquet.substring(19) : null;
    }

    static Avis avis(Fichier f, List<Fichier> tous) {
        for (Fichier g : tous) if (g != f && g.paquet.equals(f.paquet) && g.version > f.version) return new Avis(PARTIR, "ancienne version, un fichier plus récent est là");
        if (f.morphe != ABSENTE) {
            if (f.version < f.morphe) return new Avis(PARTIR, "ancienne version, ton appli Morphe est plus récente");
            return new Avis(GARDER, f.version == f.morphe ? "utile pour Morphe, c'est l'original de ton appli actuelle" : "utile pour Morphe, original plus récent que ton appli actuelle");
        }
        if (f.installee == ABSENTE) return new Avis(VOIR, "appli absente du téléphone, inutile si tu ne comptes pas la remettre");
        if (f.version > f.installee) return new Avis(GARDER, "mise à jour pas encore installée");
        String o = origine(f.paquet);
        if (o != null && f.version == f.installee) {
            for (Fichier g : tous) if (g.paquet.equals(o) && g.version == f.version) return new Avis(PARTIR, "déjà installée, et l'original est là pour la refaire");
            return new Avis(GARDER, "utile pour Morphe, seule copie de ton appli actuelle");
        }
        return new Avis(PARTIR, f.version == f.installee ? "déjà installée" : "ancienne version, l'appli installée est plus récente");
    }

    static String titre(int sens) { return sens == GARDER ? "À garder" : sens == PARTIR ? "Peut partir" : "À toi de voir"; }
}
