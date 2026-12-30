package perso.nettoyage;

import java.util.Calendar;

/** Quand passer, et quand prévenir. Aucune dépendance Android. */
final class Rythme {
    private Rythme() {}
    static final long JOUR = Regles.JOUR, HEURE = 3_600_000L;
    static final int EN_SEMAINE = 8;    // du lundi au vendredi
    static final int LARGEUR = 5;       // heures pendant lesquelles un réglage tout juste activé vaut encore pour le créneau en cours

    /**
     * Jamais avant un premier nettoyage réussi, fait à la main (dernier = 0). Ensuite, une fois par semaine au jour choisi (Calendar, 0 = peu importe, 8 = en semaine), à partir de l'heure choisie.
     * Créneau manqué (économie d'énergie, téléphone éteint ou occupé) : rattrapé dès que possible, sans attendre la semaine suivante ; « en semaine » reste du lundi au vendredi.
     */
    static boolean aFaire(boolean actif, long dernier, long reference, long maintenant, int jour, int heure, int jourReel, int heureReelle) {
        if (!actif || dernier <= 0) return false;
        if (maintenant < dernier) return true;                  // horloge reculée : ne pas rester bloqué
        if (maintenant - Math.max(dernier, reference) >= 12 * JOUR) return true;
        if (jour == EN_SEMAINE && !ouvre(jourReel)) return false;
        for (int k = 0; k <= 7; k++) {                          // dernier créneau commencé
            int depuis = heureReelle - heure + 24 * k, j = (jourReel - 1 - k + 7) % 7 + 1;
            if (depuis < 0 || (jour == EN_SEMAINE ? !ouvre(j) : jour != 0 && j != jour)) continue;
            long creneau = maintenant - depuis * HEURE;         // à une heure près
            return (depuis < LARGEUR || creneau >= reference) && creneau - dernier >= (jour == 0 || jour == EN_SEMAINE ? 7 * JOUR - 12 * HEURE : 2 * JOUR);
        }
        return false;
    }
    private static boolean ouvre(int j) { return j >= Calendar.MONDAY && j <= Calendar.FRIDAY; }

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

    /** Écran allumé : on laisse la personne tranquille, mais pas plus d'une journée. */
    static boolean patienter(boolean allume, long attente, long maintenant) { return allume && maintenant - attente < JOUR; }

    /** Au moins trois échecs de suite, étalés sur trois heures : une notification, puis une tous les trois jours au plus. */
    static boolean insister(int echecs, long depuis, long derniereAlerte, long maintenant) { return echecs >= 3 && maintenant - depuis >= 3 * HEURE && maintenant - derniereAlerte >= 3 * JOUR; }

    /** Deux semaines sans passage : une notification, puis une par semaine au plus. */
    static boolean prevenir(boolean actif, long reference, long derniereAlerte, long maintenant) {
        return actif && maintenant - reference >= 14 * JOUR && maintenant - derniereAlerte >= 7 * JOUR;
    }
}
