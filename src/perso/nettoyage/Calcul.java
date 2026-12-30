package perso.nettoyage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Combien libérer sans toucher aux applis ignorées.
 * Android ne sait pas vider le cache d'une seule appli par Shizuku : on lui donne une place à atteindre, et il efface
 * d'abord chez les applis qui dépassent le plus leur quota (cache / quota), leurs plus vieux fichiers en premier.
 * Il redescend donc les applis au même niveau. On s'arrête au-dessus du niveau de la plus « haute » des applis ignorées.
 */
final class Calcul {
    private Calcul() {}
    static final long MO = 1_000_000L, GO = 1_000_000_000L;
    static final double MARGE = 1.15;   // les tailles bougent pendant le passage

    static final class Cache {
        final int uid; final List<String> paquets = new ArrayList<>(); final long taille, quota;
        Cache(int uid, long taille, long quota) { this.uid = uid; this.taille = Math.max(0, taille); this.quota = Math.max(1, quota); }
        long fixe;                      // part qu'Android a déjà refusé de vider
        boolean prouve;                 // déjà vu se vider : le chiffre annoncé est fiable
        double niveau() { return (double) taille / quota; }
        double vidable(double plancher) { return Math.max(0, taille - Math.max(plancher * quota, fixe)); }
    }

    static final class Plan {
        long total, voulu, liberer;     // tout le cache mesuré, ce qu'on aimerait libérer, ce qu'on demandera
        double plancher;                // niveau (cache / quota) sous lequel ne pas descendre
        List<Integer> mesures = new ArrayList<>();
        Cache limite;                   // appli ignorée qui empêche d'aller plus loin
        List<Integer> surveilles = new ArrayList<>();
        long sansLimite;                // ce qu'on libérerait sans appli ignorée
        long retenu() { return Math.max(0, sansLimite - liberer); }
    }

    static Plan plan(Collection<Cache> caches, Predicate<String> ignoree, long garder) {
        Plan p = new Plan(); double haut = 0; List<Cache> libres = new ArrayList<>(); Cache limite = null;
        for (Cache c : caches) {
            p.total += c.taille;
            if (c.paquets.stream().anyMatch(ignoree)) {
                if (c.taille > 0) p.surveilles.add(c.uid);
                if (c.niveau() > haut) { haut = c.niveau(); limite = c; }
            } else { libres.add(c); if (c.taille > 3 * MO) p.mesures.add(c.uid); }
        }
        double plancher = p.plancher = haut * MARGE, possible = 0, tout = 0;
        for (Cache c : libres) { possible += c.vidable(plancher); tout += c.vidable(0); }
        p.voulu = Math.max(0, p.total - garder);
        p.liberer = Math.min(p.voulu, (long) possible);
        p.sansLimite = Math.min(p.voulu, (long) tout);
        if (p.retenu() >= 50 * MO) p.limite = limite;
        if (p.liberer < 20 * MO) p.liberer = 0;     // pas la peine de déranger le téléphone
        return p;
    }

    /** Part estimée de chaque appli : Android les ramène au même niveau. Du plus gros au plus petit ; la somme fait exactement « liberer ». */
    static Map<Cache, Long> parts(Collection<Cache> caches, Predicate<String> ignoree, Plan p) {
        Map<Cache, Long> r = new LinkedHashMap<>(); if (p.liberer <= 0) return r;
        List<Cache> l = new ArrayList<>(); double bas = p.plancher, haut = p.plancher;
        for (Cache c : caches) if (c.niveau() > p.plancher && c.paquets.stream().noneMatch(ignoree)) { l.add(c); haut = Math.max(haut, c.niveau()); }
        for (int i = 0; i < 80; i++) { double m = (bas + haut) / 2, s = 0; for (Cache c : l) s += c.vidable(m); if (s > p.liberer) bas = m; else haut = m; }
        double niveau = haut; long reste = p.liberer; List<Cache> tri = new ArrayList<>(l); tri.sort((x, y) -> Double.compare(y.vidable(niveau), x.vidable(niveau)));
        for (Cache c : tri) { long v = Math.min(reste, (long) c.vidable(niveau)); if (v > 0) { r.put(c, v); reste -= v; } }
        if (reste > 0 && !r.isEmpty()) r.merge(r.keySet().iterator().next(), reste, Long::sum);      // arrondis
        return r;
    }

    /** Après un passage : ce qu'une appli a gardé alors qu'Android est descendu nettement plus bas chez une autre. 0 si rien n'indique un refus. */
    static long refus(long avant, long apres, long quota, double plusBas) { return apres > 10 * MO && plusBas < Double.MAX_VALUE && avant - apres < avant / 2 && (double) apres / Math.max(1, quota) > plusBas * 1.5 ? apres : 0; }

    /** Android a-t-il vraiment vidé cette appli, au moins jusqu'au niveau atteint chez les autres ? */
    static boolean prouve(long avant, long apres, long quota, double plusBas) { return avant - apres > 10 * MO && (apres < avant / 2 || plusBas < Double.MAX_VALUE && (double) apres / Math.max(1, quota) <= plusBas * 1.5); }

    /** Dans les parts estimées, ce qui vient d'applis déjà vues se vider. */
    static long sur(Map<Cache, Long> parts) { long s = 0; for (Map.Entry<Cache, Long> e : parts.entrySet()) if (e.getKey().prouve) s += e.getValue(); return s; }

    /** Le chiffre à annoncer : un seul s'il est fiable, sinon la part sûre et le maximum. { chiffre, suite }. */
    static String[] annonce(long sur, long max) {
        if (max <= 0) return new String[] {taille(0), "à libérer"};
        String a = taille(sur), b = taille(max);
        if (sur >= max * 0.85 || a.equals(b)) return new String[] {b, "environ, à libérer"};
        if (sur < 50 * MO || sur < max / 10) return new String[] {b, "à libérer au maximum"};
        return new String[] {a, "à libérer, peut-être jusqu'à " + b};
    }

    /** Étapes de 25 Mo à 500 Mo : assez fines pour s'arrêter à temps, assez peu pour finir vite. */
    static int etapes(long aLiberer) { return (int) Math.max(1, Math.min(40, Math.max(Math.min(8, aLiberer / (25 * MO)), aLiberer / (500 * MO)))); }

    /** Une appli ignorée a-t-elle perdu du cache pendant le passage ? */
    static boolean entamee(long avant, long maintenant) { return avant - maintenant > Math.max(2 * MO, avant / 20); }

    /** Regroupe par identifiant Android : des applis sœurs partagent le même cache. */
    static Map<Integer, Cache> grouper(List<Object[]> lignes) {   // { uid, paquet, taille, quota }
        Map<Integer, Cache> m = new LinkedHashMap<>();
        for (Object[] l : lignes) m.computeIfAbsent((Integer) l[0], u -> new Cache(u, (Long) l[2], (Long) l[3])).paquets.add((String) l[1]);
        return m;
    }

    static String taille(long o) {
        o = Math.max(0, o);
        if (o >= GO) return String.format(java.util.Locale.FRENCH, o >= 100 * GO ? "%.0f Go" : "%.1f Go", o / 1e9);
        if (o >= MO) return Math.round(o / 1e6) + " Mo";
        if (o >= 1000) return Math.round(o / 1e3) + " Ko";
        return o + " o";
    }
}
