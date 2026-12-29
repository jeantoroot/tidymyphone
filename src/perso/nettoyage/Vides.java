package perso.nettoyage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Dossiers vides du stockage partagé, hors « Android » : là-bas, ils appartiennent aux applis installées. Aucune dépendance Android. */
final class Vides {
    private Vides() {}

    /** Dossiers d'Android et de l'appareil photo : attendus à leur place, même vides. */
    private static final Set<String> RACINE = Set.of("android", "alarms", "audiobooks", "dcim", "documents", "download", "movies", "music", "notifications", "pictures", "podcasts", "recordings", "ringtones"),
        PARTOUT = Set.of("camera", "screenshots", "screen recordings", "voice recorder", "call");
    private static final int PROFONDEUR = 12;

    private static boolean garde(File d, int niveau) {
        String n = d.getName().toLowerCase(Locale.ROOT); return n.startsWith(".") || PARTOUT.contains(n) || niveau == 1 && RACINE.contains(n);
    }

    private static boolean dossier(File d) { return Files.isDirectory(d.toPath(), LinkOption.NOFOLLOW_LINKS); }

    /** Vrai si le dossier ne contient que des dossiers vides. Illisible, lien, dossier caché ou attendu : faux. */
    private static boolean vide(File d, int niveau) {
        if (niveau > PROFONDEUR || !dossier(d) || garde(d, niveau)) return false;
        File[] f = d.listFiles(); if (f == null) return false;
        for (File x : f) if (!vide(x, niveau + 1)) return false;
        return true;
    }

    /** Les plus hauts dossiers entièrement vides, inchangés depuis 7 jours, en chemins relatifs. */
    static List<String> chercher(File base, long maintenant) { List<String> l = new ArrayList<>(); chercher(base, "", 0, maintenant, l); return l; }

    private static void chercher(File d, String chemin, int niveau, long maintenant, List<String> l) {
        File[] f = d.listFiles(); if (f == null || niveau >= PROFONDEUR) return;
        for (File x : f) {
            if (l.size() >= 300 || !dossier(x) || x.getName().startsWith(".") || niveau == 0 && x.getName().equalsIgnoreCase("Android")) continue;
            String c = chemin + x.getName();
            if (!vide(x, niveau + 1)) chercher(x, c + "/", niveau + 1, maintenant, l); else if (maintenant - x.lastModified() >= 7 * Regles.JOUR) l.add(c);
        }
    }

    /** Vérifie à nouveau, puis retire les dossiers un à un. Files.delete refuse un dossier non vide : un fichier arrivé entre-temps est sauf. */
    static boolean effacer(File base, String chemin) {
        String[] parts = chemin.split("/"); File d = base;
        for (int i = 0; i < parts.length; i++) {
            if (parts[i].isEmpty() || parts[i].startsWith(".") || i == 0 && parts[i].equalsIgnoreCase("Android")) return false;
            d = new File(d, parts[i]); if (!dossier(d)) return false;
        }
        return vide(d, parts.length) && retirer(d);
    }

    private static boolean retirer(File d) {
        File[] f = d.listFiles(); if (f == null) return false;
        for (File x : f) if (!dossier(x) || !retirer(x)) return false;
        try { Files.delete(d.toPath()); return true; } catch (IOException e) { return false; }
    }
}
