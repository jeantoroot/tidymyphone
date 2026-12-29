package perso.nettoyage;

import java.util.Calendar;

/** Quand passer, et quand prévenir. Aucune dépendance Android. */
final class Rythme {
    private Rythme() {}
    static final long JOUR = Regles.JOUR, HEURE = 3_600_000L;
    static final int EN_SEMAINE = 8;    // du lundi au vendredi
    static final int LARGEUR = 5;       // heures pendant lesquelles le passage peut démarrer

    /**
     * Jamais avant un premier nettoyage réussi, fait à la main (dernier = 0). Ensuite, une fois par semaine au jour choisi (Calendar, 0 = peu importe, 8 = en semaine),
     * dans les cinq heures qui suivent l'heure choisie. En retard : n'importe quel jour à cette heure, puis à toute heure.
     */
    static boolean aFaire(boolean actif, long dernier, long reference, long maintenant, int jour, int heure, int jourReel, int heureReelle) {
        if (!actif || dernier <= 0) return false;
        long ecart = maintenant - dernier, retard = maintenant - Math.max(dernier, reference);
        if (ecart < 0) return true;                             // horloge reculée : ne pas rester bloqué
        if (retard >= 12 * JOUR) return true;
        if ((heureReelle - heure + 24) % 24 >= LARGEUR) return false;
        if (retard >= 10 * JOUR) return true;
        if (jour == 0) return ecart >= 7 * JOUR - 12 * HEURE;
        int debut = heureReelle < heure ? (jourReel + 5) % 7 + 1 : jourReel;      // le créneau a pu commencer la veille
        if (jour == EN_SEMAINE) return debut >= Calendar.MONDAY && debut <= Calendar.FRIDAY && ecart >= 7 * JOUR - 12 * HEURE;
        return debut == jour && ecart >= 2 * JOUR;
    }

    /** Premier moment où le passage sera permis, ou 0. */
    static long prochain(boolean actif, long dernier, long reference, long maintenant, int jour, int heure) {
        Calendar c = Calendar.getInstance(); c.setTimeInMillis(maintenant);
        for (int i = 0; i < 24 * 16; i++) {
            if (aFaire(actif, dernier, reference, c.getTimeInMillis(), jour, heure, c.get(Calendar.DAY_OF_WEEK), c.get(Calendar.HOUR_OF_DAY))) return c.getTimeInMillis();
            c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0); c.add(Calendar.HOUR_OF_DAY, 1);
        }
        return 0;
    }

    static boolean batterieSuffit(int niveau, boolean enCharge, int minimum) { return enCharge || niveau >= minimum; }

    /** Sans nettoyage automatique : un rappel tous les quinze jours, en journée. Un nettoyage à la main remet le compte à zéro. */
    static final int RAPPEL = 15;
    static boolean rappeler(boolean actif, long reference, long maintenant, int heure) { return actif && heure >= 9 && heure < 19 && (maintenant < reference || maintenant - reference >= RAPPEL * JOUR); }

    /** Deux semaines sans passage : une notification, puis une par semaine au plus. */
    static boolean prevenir(boolean actif, long reference, long derniereAlerte, long maintenant) {
        return actif && maintenant - reference >= 14 * JOUR && maintenant - derniereAlerte >= 7 * JOUR;
    }
}
