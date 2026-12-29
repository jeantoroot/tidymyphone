package perso.nettoyage;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

/** Fichiers strictement identiques, comparés par leur contenu. Aucune dépendance Android. */
final class Copies {
    private Copies() {}

    static final long MINIMUM = 100_000; static final int GROUPES = 300, JOURS = 30;
    static final int RANGE = 0, RECENT = 1, ANCIEN = 2;

    static final class Copie { final String chemin; final long date; boolean enlever; Copie(String chemin, long date) { this.chemin = chemin; this.date = date; } }
    static final class Groupe { final long taille; final List<Copie> copies = new ArrayList<>(); Groupe(long taille) { this.taille = taille; } int restantes() { int n = 0; for (Copie c : copies) if (!c.enlever) n++; return n; } }

    // ---- Où chercher ----

    /** Sons du téléphone : le même sert de sonnerie et de réveil. Sauvegardes : les copies y sont voulues. */
    private static final Set<String> SONS = Set.of("alarms", "ringtones", "notifications"), SAUVEGARDES = Set.of("databases", "database", "backup", "backups", "sauvegarde", "sauvegardes");

    /** Chemin relatif où l'on accepte de chercher et d'enlever. */
    static boolean permis(String chemin) {
        String[] p = chemin.toLowerCase(Locale.ROOT).split("/", -1);
        for (int i = 0; i < p.length; i++) if (p[i].isEmpty() || p[i].startsWith(".") || i < p.length - 1 && SAUVEGARDES.contains(p[i])) return false;
        if (SONS.contains(p[0])) return false;
        return !p[0].equals("android") || p.length > 1 && p[1].equals("media");
    }

    private static BasicFileAttributes fichier(File f) {
        try { BasicFileAttributes a = Files.readAttributes(f.toPath(), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS); return a.isRegularFile() ? a : null; } catch (IOException e) { return null; }
    }

    private static void parcourir(File d, String chemin, Map<Long, List<String>> l, BooleanSupplier stop) {
        File[] f = d.listFiles(); if (f == null) return;
        for (File x : f) {
            if (stop.getAsBoolean()) return;
            String c = chemin + x.getName(); boolean dossier = Files.isDirectory(x.toPath(), LinkOption.NOFOLLOW_LINKS);
            if (dossier && c.equalsIgnoreCase("Android")) { parcourir(new File(x, "media"), c + "/media/", l, stop); continue; }
            if (!permis(dossier ? c + "/x" : c)) continue;
            if (dossier) parcourir(x, c + "/", l, stop);
            else { BasicFileAttributes a = fichier(x); if (a != null && a.size() >= MINIMUM) l.computeIfAbsent(a.size(), k -> new ArrayList<>()).add(c); }
        }
    }

    // ---- Comparer ----

    /** Taille d'abord, puis empreinte du début, puis empreinte du contenu entier. Les plus gros gains en premier. */
    static List<Groupe> chercher(File base, BooleanSupplier stop) throws IOException {
        Map<Long, List<String>> tailles = new HashMap<>(); parcourir(base, "", tailles, stop); List<Groupe> r = new ArrayList<>();
        for (Map.Entry<Long, List<String>> e : tailles.entrySet()) {
            if (e.getValue().size() < 2) continue;
            for (List<String> debut : trier(base, e.getValue(), 65_536, stop)) for (List<String> pareils : trier(base, debut, Long.MAX_VALUE, stop)) {
                Groupe g = new Groupe(e.getKey()); for (String c : pareils) g.copies.add(new Copie(c, new File(base, c).lastModified())); r.add(g);
            }
        }
        r.sort((a, b) -> Long.compare(b.taille * (b.copies.size() - 1), a.taille * (a.copies.size() - 1)));
        return r.size() > GROUPES ? new ArrayList<>(r.subList(0, GROUPES)) : r;
    }

    private static List<List<String>> trier(File base, List<String> l, long limite, BooleanSupplier stop) {
        Map<String, List<String>> m = new HashMap<>();
        for (String c : l) { if (stop.getAsBoolean()) return List.of(); try { m.computeIfAbsent(empreinte(new File(base, c), limite), k -> new ArrayList<>()).add(c); } catch (IOException illisible) { /* laissé de côté */ } }
        List<List<String>> r = new ArrayList<>(); for (List<String> x : m.values()) if (x.size() > 1) r.add(x); return r;
    }

    private static String empreinte(File f, long limite) throws IOException {
        try (InputStream i = Files.newInputStream(f.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[65_536]; long lu = 0; int n;
            while (lu < limite && (n = i.read(b)) > 0) { d.update(b, 0, n); lu += n; }
            StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString();
        } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    /** readNBytes n'existe qu'à partir d'Android 13. */
    private static int remplir(InputStream i, byte[] b) throws IOException { int n = 0, k; while (n < b.length && (k = i.read(b, n, b.length - n)) > 0) n += k; return n; }

    private static boolean identiques(File a, File b) throws IOException {
        try (InputStream x = Files.newInputStream(a.toPath(), LinkOption.NOFOLLOW_LINKS); InputStream y = Files.newInputStream(b.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            byte[] p = new byte[65_536], q = new byte[65_536]; int n;
            do { n = remplir(x, p); if (n != remplir(y, q) || !Arrays.equals(p, 0, n, q, 0, n)) return false; } while (n > 0);
            return true;
        }
    }

    // ---- Règles ----

    /** 0 : dossier choisi ; 1 : sous-dossier de Téléchargements ; 2 : WhatsApp et autres applis ; 3 : Téléchargements ou racine, en vrac. */
    static int rang(String chemin) {
        String c = chemin.toLowerCase(Locale.ROOT); int n = c.split("/").length;
        if (n == 1) return 3;
        if (c.startsWith("download/")) return n == 2 ? 3 : 1;
        return c.startsWith("android/") ? 2 : 0;
    }

    /** Nom de copie : « photo (1).jpg », « photo - Copie.jpg », « photo copy.jpg ». */
    static boolean nomDeCopie(String chemin) { return chemin.substring(chemin.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT).matches(".*(\\(\\d{1,3}\\)|[ _-](copie|copy)( ?\\d{1,3})?)(\\.[a-z0-9]{1,5})?"); }

    /** Coche toutes les copies sauf une. */
    static void cocher(Groupe g, int regle) {
        Comparator<Copie> range = Comparator.<Copie>comparingInt(c -> rang(c.chemin)).thenComparing(c -> nomDeCopie(c.chemin)).thenComparingLong(c -> c.date).thenComparing(c -> c.chemin.length()).thenComparing(c -> c.chemin), k = range;
        if (regle == RECENT) k = Comparator.<Copie>comparingLong(c -> -c.date).thenComparing(range); else if (regle == ANCIEN) k = Comparator.<Copie>comparingLong(c -> c.date).thenComparing(range);
        Copie garde = g.copies.stream().min(k).get(); for (Copie c : g.copies) c.enlever = c != garde;
    }

    // ---- Corbeille : le fichier reste dans son dossier, renommé comme le fait Android ----

    static String nomCorbeille(String chemin, long maintenant) { int p = chemin.lastIndexOf('/') + 1; return chemin.substring(0, p) + ".trashed-" + (maintenant / 1000 + JOURS * 86_400L) + "-" + chemin.substring(p); }

    /** Met une copie de côté si, à cet instant, un des exemplaires gardés existe et a exactement le même contenu. Renvoie son nouveau chemin, ou null. */
    static String ecarter(File base, String chemin, long taille, long date, List<String> gardes, long maintenant) throws IOException {
        File f = new File(base, chemin); BasicFileAttributes a = permis(chemin) ? fichier(f) : null;
        if (a == null || a.size() != taille || f.lastModified() != date) return null;
        boolean sur = false;
        for (String g : gardes) {
            File k = new File(base, g); BasicFileAttributes b = permis(g) ? fichier(k) : null;
            if (b == null || g.equalsIgnoreCase(chemin) || a.fileKey() != null && a.fileKey().equals(b.fileKey()) || b.size() != taille) continue;      // le même fichier sous deux noms n'est pas un double
            if (identiques(f, k)) { sur = true; break; }
        }
        if (!sur) return null;
        String n = nomCorbeille(chemin, maintenant); File c = new File(base, n);
        if (Files.exists(c.toPath(), LinkOption.NOFOLLOW_LINKS)) return null;
        try { Files.move(f.toPath(), c.toPath()); } catch (IOException e) { return null; }
        return n;
    }

    /** Remet un fichier à sa place, sans rien écraser. */
    static boolean remettre(File base, String corbeille, String origine) {
        int p = origine.lastIndexOf('/') + 1;
        if (!permis(origine) || !corbeille.startsWith(origine.substring(0, p)) || !corbeille.substring(p).matches("\\.trashed-\\d{10}-.+") || !corbeille.substring(p + 20).equals(origine.substring(p))) return false;
        File c = new File(base, corbeille), f = new File(base, origine); if (fichier(c) == null || Files.exists(f.toPath(), LinkOption.NOFOLLOW_LINKS)) return false;
        try { Files.move(c.toPath(), f.toPath()); return true; } catch (IOException e) { return false; }
    }
}
