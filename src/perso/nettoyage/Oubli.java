package perso.nettoyage;

/** Applis archivées ou plus ouvertes : lesquelles proposer, et quoi vérifier avant de désinstaller. Aucune dépendance Android. */
final class Oubli {
    private Oubli() {}
    static final int MOIS = 3; private static final long DUREE = MOIS * 30 * Regles.JOUR;

    /** Date qui compte : la dernière ouverture, sinon l'installation. */
    static long repere(long vue, long installee) { return Math.max(vue, installee); }
    static boolean ancienne(long vue, long installee, long maintenant) { long r = repere(vue, installee); return r > 0 && maintenant - r >= DUREE; }

    /** Certaines applis d'usine portent une date d'installation fausse, 1970 ou 2009 : on ne l'affiche pas. */
    static String phrase(boolean archivee, long date, long maintenant) { return maintenant - date > 15 * 365 * Regles.JOUR ? archivee ? "archivée" : "aucune ouverture connue" : (archivee ? "archivée depuis " : "pas ouverte depuis ") + depuis(date, maintenant); }

    static String depuis(long date, long maintenant) {
        long j = Math.max(0, maintenant - date) / Regles.JOUR; if (j >= 365) return j >= 730 ? j / 365 + " ans" : "un an"; return j >= 60 ? j / 30 + " mois" : j >= 30 ? "un mois" : j > 1 ? j + " jours" : "peu";
    }

    /** « motif » : raison de protection de l'appli (Regles), ou null. */
    static String conseil(String motif, boolean archivee) {
        String t = "Tout ce qu'elle garde sur le téléphone sera effacé pour de bon : réglages, connexion, fichiers et notes non synchronisés.\n\n"
            + (archivee ? "Si tu veux récupérer quelque chose, touche « Remettre l'appli », ouvre-la, puis sauvegarde." : "Avant, ouvre-la et vérifie que ce qui compte est sauvegardé ou synchronisé avec un compte.");
        if ("mots de passe ou codes".equals(motif)) t += "\n\nAttention : ses codes ou mots de passe peuvent être nécessaires pour ouvrir d'autres comptes. Transfère-les d'abord.";
        else if ("messagerie".equals(motif)) t += "\n\nAttention : tes conversations peuvent n'exister que sur ce téléphone. Fais d'abord une sauvegarde dans l'appli.";
        else if ("banque ou paiement".equals(motif)) t += "\n\nAttention : elle sert peut-être à valider des paiements. Garde un autre moyen de le faire.";
        else if (motif != null) t += "\n\nAttention : c'est une appli sensible (" + motif + ").";
        return t;
    }
}
