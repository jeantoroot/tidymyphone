package perso.nettoyage;

/** Comparaison de numéros de version : « 3.10 » vient après « 3.9 ». Aucune dépendance Android. */
final class Version {
    private Version() {}
    static boolean plusRecente(String a, String b) {
        int[] x = nombres(a), y = nombres(b); if (x == null || y == null) return false;
        for (int i = 0; i < Math.max(x.length, y.length); i++) { int d = (i < x.length ? x[i] : 0) - (i < y.length ? y[i] : 0); if (d != 0) return d > 0; }
        return false;
    }
    private static int[] nombres(String s) {
        if (s == null || !s.matches("v?\\d{1,6}(\\.\\d{1,6}){0,3}")) return null; String[] m = (s.startsWith("v") ? s.substring(1) : s).split("\\."); int[] n = new int[m.length];
        for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(m[i]); return n;
    }
}
