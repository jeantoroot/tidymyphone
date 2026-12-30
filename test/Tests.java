package perso.nettoyage;

import java.util.*;

public class Tests {
    static int ok, ko;
    static void v(String nom, boolean b) { if (b) ok++; else { ko++; System.out.println("ECHEC : " + nom); } }
    static Calcul.Cache c(int uid, String p, long mo, long quotaMo) { Calcul.Cache c = new Calcul.Cache(uid, mo * Calcul.MO, quotaMo * Calcul.MO); c.paquets.add(p); return c; }

    /** Imite Android : vide toujours l'appli au niveau le plus haut, par petits fichiers, jusqu'à la place demandée. */
    static Map<Integer, Long> android(List<Calcul.Cache> l, long liberer) {
        Map<Integer, Long> t = new HashMap<>(); for (Calcul.Cache c : l) t.put(c.uid, c.taille);
        while (liberer > 0) {
            Calcul.Cache h = Collections.max(l, Comparator.comparingDouble(c -> (double) t.get(c.uid) / c.quota));
            long f = Math.min(Calcul.MO, t.get(h.uid)); if (f == 0) break; t.merge(h.uid, -f, Long::sum); liberer -= f;
        }
        return t;
    }

    public static void main(String[] a) {
        Set<String> r = Set.of("com.clavier.maison");
        for (String p : new String[] {"com.whatsapp", "com.whatsapp.w4b", "fr.creditagricole.androidapp", "com.ubs.swidKXJ.android", "com.x8bit.bitwarden", "fr.gouv.ants.franceidentite", "com.clavier.maison",
            "org.telegram.messenger", "org.telegram.messenger.web", "moe.shizuku.privileged.api", "io.github.jeantoroot.tidymyphone", "com.inconnu.mobile.bank", "org.kiwix.kiwixmobile", "app.organicmaps", "com.google.ai.edge.gallery", "com.cic_prod.bad", "com.samsung.android.spaymini"})
            v("protégée " + p, Regles.protection(p, r) != null);
        for (String p : new String[] {"com.zhiliaoapp.musically", "com.instagram.android", "com.google.android.youtube", "app.morphe.android.youtube", "com.android.chrome", "com.bankai.jeu", "com.ingress.jeu", "com.spotify.music"})
            v("libre " + p, Regles.protection(p, r) == null);
        v("choix à la main : ignorer", Regles.ignoree("com.spotify.music", r, Set.of("com.spotify.music"), Set.of()));
        v("choix à la main : autoriser", !Regles.ignoree("com.whatsapp", r, Set.of(), Set.of("com.whatsapp")));

        for (String s : new String[] {"com.a.b", "fr.x_y.Z9"}) v("paquet " + s, Regles.nomDePaquet(s));
        for (String s : new String[] {"..", ".", "", "com", ".nomedia", "com..a", "com.a/../b", "com.a b", "Mes photos", "com.9a", null}) v("pas paquet " + s, !Regles.nomDePaquet(s));

        long J = Regles.JOUR, n = 1000 * J;
        for (String s : new String[] {"files/IMG_1.JPG", "files/x.msgstore.db.crypt15", "files/n.pdf", "files/dessin.png", "files/save/slot1.dat", "files/save_1.dat", "files/notes.db", "files/Download/a.zip", "files/liste.txt", "files/world.sav", "files/Backups/x.zip", "files/voix.m4a"}) v("personnel " + s, Regles.personnel("data", s));
        for (String s : new String[] {"cache/a.jpg", "files/image_cache/b.png", "files/a.log", "files/journal", "files/.nomedia", "files/log/x.txt", "files/lib.so", "files/il2cpp/a.png", "files/analytics.db", "files/bundle.zip", "files/licenses.txt", "files/UnityAds/v.mp4", "files/config.json"}) v("banal " + s, !Regles.personnel("data", s));
        v("média", Regles.personnel("media", "a.zip") && Regles.personnel("media", "Images/a.jpg") && !Regles.personnel("media", ".cache/a.jpg") && !Regles.personnel("media", ".nomedia")); v("jeu", !Regles.personnel("obb", "main.1.com.jeu.obb") && !Regles.personnel("obb", "a.mp4"));
        v("reste sûr", Regles.doute("com.jeu.vieux", 4, 0, true) == null); v("reste vide", Regles.doute("com.whatsapp", 0, 0, true) == null); v("reste avec photos", Regles.doute("com.jeu.vieux", 4, 3, true) != null); v("reste illisible", Regles.doute("com.jeu.vieux", 0, 0, false) != null);
        v("reste sensible", Regles.doute("com.whatsapp", 4, 0, true) != null && Regles.doute("com.x8bit.bitwarden", 4, 0, true) != null); v("reste de banque sans rien de personnel", Regles.doute("fr.creditagricole.androidapp", 4, 0, true) == null); v("cache des SMS libre", Regles.protection("com.google.android.apps.messaging", r) == null);
        Set<String> la = Set.of("com.tencent.mm", "org.la"); v("racine", Regles.resteRacine("com.vieux.jeu", la) && !Regles.resteRacine("com.tencent", la) && !Regles.resteRacine("org.la", la) && !Regles.resteRacine("org.la.plus", la) && !Regles.resteRacine("photos.vacances", la) && !Regles.resteRacine("Documents", la) && !Regles.resteRacine("../com.a", la));

        List<Calcul.Cache> l = List.of(c(1, "video", 9000, 64), c(2, "web", 3000, 300), c(3, "jeu", 200, 64), c(4, "sms", 90, 64), c(5, "petit", 5, 64));
        Calcul.Plan p = Calcul.plan(l, "sms"::equals, Calcul.GO);
        v("total", p.total == 12295 * Calcul.MO); v("voulu", p.voulu == 11295 * Calcul.MO); v("sans limite", p.liberer == p.voulu && p.limite == null);
        Map<Integer, Long> t = android(l, p.liberer);
        v("ignorée intacte", t.get(4) == 90 * Calcul.MO); v("petite intacte", t.get(5) == 5 * Calcul.MO); v("reste ce qu'on garde", Math.abs(t.values().stream().mapToLong(x -> x).sum() - Calcul.GO) < 2 * Calcul.MO);
        p = Calcul.plan(l, "sms"::equals, 0); t = android(l, p.liberer);
        v("vidage complet : ignorée intacte", t.get(4) == 90 * Calcul.MO); v("vidage complet : limité", p.liberer < p.voulu && p.limite != null && p.limite.uid == 4);
        p = Calcul.plan(l, "video"::equals, Calcul.GO); v("ignorée la plus haute : rien", p.liberer == 0 && p.limite.uid == 1);
        p = Calcul.plan(l, x -> false, 20 * Calcul.GO); v("peu de cache : rien", p.liberer == 0 && p.limite == null && p.voulu == 0);
        Random h = new Random(7); boolean toujours = true;
        for (int i = 0; i < 300; i++) {
            List<Calcul.Cache> q = new ArrayList<>(); for (int u = 0; u < 12; u++) q.add(c(u, "p" + u, h.nextInt(3000), 32 + h.nextInt(400)));
            Set<String> ig = Set.of("p" + h.nextInt(6), "p" + (6 + h.nextInt(6)));
            Map<Integer, Long> x = android(q, Calcul.plan(q, ig::contains, h.nextInt(2000) * Calcul.MO).liberer);
            for (Calcul.Cache k : q) if (ig.contains(k.paquets.get(0)) && x.get(k.uid) != k.taille) toujours = false;
        }
        v("300 cas au hasard : ignorées intactes", toujours);
        Conseil.Fichier yt = fichier("com.google.android.youtube", 20, 10, 20), ytVieux = fichier("com.google.android.youtube", 15, 10, 20), ytNeuf = fichier("com.google.android.youtube", 25, 10, 20), mu = fichier("com.google.android.apps.youtube.music", 30, -1, 30), muMod = fichier("app.morphe.android.apps.youtube.music", 30, 30, -1);
        v("original Morphe gardé", sens(yt, yt) == Conseil.GARDER); v("original plus récent gardé", sens(ytNeuf, ytNeuf) == Conseil.GARDER); v("vieil original", sens(ytVieux, ytVieux) == Conseil.PARTIR); v("doublon plus ancien", sens(yt, yt, ytNeuf) == Conseil.PARTIR);
        v("modifiée refaisable", sens(muMod, mu, muMod) == Conseil.PARTIR); v("original de la modifiée gardé", sens(mu, mu, muMod) == Conseil.GARDER); v("modifiée seule copie", sens(muMod, muMod) == Conseil.GARDER);
        v("microG n'a pas d'original", Conseil.origine("app.morphe.android.gms") == null); v("noms Morphe", Conseil.modifiee("com.google.android.youtube").equals("app.morphe.android.youtube") && Conseil.origine("app.morphe.android.youtube").equals("com.google.android.youtube") && Conseil.modifiee("org.x") == null);
        Conseil.Fichier maj = fichier("a.b", 3, 2, -1), pareil = fichier("a.b", 2, 2, -1), absent = fichier("a.b", 2, -1, -1);
        v("mise à jour gardée", sens(maj, maj) == Conseil.GARDER); v("déjà installée", sens(pareil, pareil) == Conseil.PARTIR); v("absente : à voir", sens(absent, absent) == Conseil.VOIR);
        rythme(); parts(); refus(); v("version suivante", Version.plusRecente("v3.10", "3.9")); v("même version", !Version.plusRecente("3.0", "3.0.0")); v("version passée", !Version.plusRecente("2.9", "3.0")); v("bêta", Version.plusRecente("v0.4", "0.3") && Version.plusRecente("v0.10", "0.9") && Version.plusRecente("v1.0", "0.10") && !Version.plusRecente("v0.3", "0.3") && !Version.plusRecente("v0.3", "1.3")); v("version illisible", !Version.plusRecente("beta", "3.0"));
        dossiersVides(); copies();
        v("étapes", Calcul.etapes(20 * Calcul.MO) == 1 && Calcul.etapes(121 * Calcul.MO) == 4 && Calcul.etapes(Calcul.GO) == 8 && Calcul.etapes(25 * Calcul.GO) == 40);
        v("entamée", Calcul.entamee(100 * Calcul.MO, 90 * Calcul.MO)); v("pas entamée", !Calcul.entamee(100 * Calcul.MO, 97 * Calcul.MO)); v("grossie", !Calcul.entamee(1, Calcul.GO));
        List<Object[]> lg = new ArrayList<>(); lg.add(new Object[] {7, "a", 5L, 1L}); lg.add(new Object[] {7, "b", 5L, 1L});
        v("uid partagé compté une fois", Calcul.grouper(lg).size() == 1 && Calcul.grouper(lg).get(7).paquets.size() == 2 && Calcul.grouper(lg).get(7).taille == 5);
        v("tailles", Calcul.taille(25_340_000_000L).equals("25,3 Go") && Calcul.taille(117_000).equals("117 Ko") && Calcul.taille(3_400_000).equals("3 Mo") && Calcul.taille(12).equals("12 o"));

        v("pas d'alerte à 10 jours", !Rythme.prevenir(true, n, 0, n + 10 * J)); v("alerte à 14 jours", Rythme.prevenir(true, n, 0, n + 14 * J)); v("une par semaine", !Rythme.prevenir(true, n, n + 14 * J, n + 16 * J));

        System.out.println(ok + " vérifications réussies, " + ko + " échec(s)");
        if (ko > 0) System.exit(1);
    }

    private static Conseil.Fichier fichier(String p, long v, long installee, long morphe) { Conseil.Fichier f = new Conseil.Fichier(p, v); f.installee = installee; f.morphe = morphe; return f; }
    private static int sens(Conseil.Fichier f, Conseil.Fichier... tous) { return Conseil.avis(f, java.util.List.of(tous)).sens; }

    private static void dossiersVides() {
        try {
            java.io.File b = java.nio.file.Files.createTempDirectory("vides").toFile(); long t = System.currentTimeMillis() + 8 * Regles.JOUR;
            for (String x : new String[] {"DCIM/Camera", "DCIM/CapCut", "DCIM/.Collage", "Music", "Projet/a/b", "Projet/c", "Plein/vide", "Android/data/org.appli/files", "Cache/.garde", "Lu/x"}) new java.io.File(b, x).mkdirs();
            java.nio.file.Files.write(new java.io.File(b, "Plein/note.txt").toPath(), new byte[] {1});
            java.util.List<String> l = Vides.chercher(b, t); java.util.Collections.sort(l);
            v("dossiers vides trouvés : " + l, l.equals(java.util.List.of("DCIM/CapCut", "Lu", "Plein/vide", "Projet"))); v("récents laissés", Vides.chercher(b, t - 7 * Regles.JOUR).isEmpty());
            java.nio.file.Files.write(new java.io.File(b, "Lu/x/arrive.txt").toPath(), new byte[] {1});
            v("fichier arrivé entre-temps", !Vides.effacer(b, "Lu") && new java.io.File(b, "Lu/x/arrive.txt").exists());
            v("vide effacé", Vides.effacer(b, "Projet") && !new java.io.File(b, "Projet").exists());
            v("refus", !Vides.effacer(b, "Android/data/org.appli/files") && !Vides.effacer(b, "Music") && !Vides.effacer(b, "DCIM/Camera") && !Vides.effacer(b, "../" + b.getName() + "/Plein/vide") && !Vides.effacer(b, "Plein") && !Vides.effacer(b, "DCIM/.Collage") && !Vides.effacer(b, "") && !Vides.effacer(b, "absent"));
            v("le reste est intact", new java.io.File(b, "Android/data/org.appli/files").isDirectory() && new java.io.File(b, "Plein/note.txt").exists() && new java.io.File(b, "Plein/vide").isDirectory() && new java.io.File(b, "DCIM/Camera").isDirectory());
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private static void ecrire(java.io.File b, String c, int graine, int taille, long date) throws java.io.IOException {
        java.io.File f = new java.io.File(b, c); f.getParentFile().mkdirs(); byte[] x = new byte[taille]; new java.util.Random(graine).nextBytes(x); java.nio.file.Files.write(f.toPath(), x); f.setLastModified(date);
    }
    private static String garde(int regle, String... cheminsEtDates) {
        Copies.Groupe g = new Copies.Groupe(1); for (int i = 0; i < cheminsEtDates.length; i += 2) g.copies.add(new Copies.Copie(cheminsEtDates[i], Long.parseLong(cheminsEtDates[i + 1])));
        Copies.cocher(g, regle); String r = ""; for (Copies.Copie c : g.copies) if (!c.enlever) r += c.chemin; return r;
    }

    private static void copies() {
        try {
            java.io.File b = java.nio.file.Files.createTempDirectory("copies").toFile(); long t = 1_700_000_000_000L; int k = 200_000;
            ecrire(b, "DCIM/a.jpg", 1, k, t); ecrire(b, "Download/a (1).jpg", 1, k, t + 5000); ecrire(b, "Android/media/com.whatsapp/WhatsApp/Media/a.jpg", 1, k, t + 9000);
            ecrire(b, "DCIM/autre.jpg", 2, k, t); ecrire(b, "Download/petit1", 3, 500, t); ecrire(b, "Download/petit2", 3, 500, t);
            for (String x : new String[] {"Ringtones/s.mp3", "Alarms/s.mp3", "Android/data/a.b/s.mp3", ".cache/s.mp3", "DCIM/.thumb/s.mp3", "WhatsApp/Databases/s.mp3", "Music/s.mp3"}) ecrire(b, x, 4, k, t);
            byte[] fin = java.nio.file.Files.readAllBytes(new java.io.File(b, "DCIM/a.jpg").toPath()); fin[k - 1]++; java.nio.file.Files.write(new java.io.File(b, "DCIM/presque.jpg").toPath(), fin);
            java.util.List<Copies.Groupe> l = Copies.chercher(b, () -> false);
            v("un seul groupe de trois", l.size() == 1 && l.get(0).copies.size() == 3 && l.get(0).taille == k);
            Copies.cocher(l.get(0), Copies.RANGE); v("un exemplaire gardé", l.get(0).restantes() == 1);
            v("règle rangé", garde(0, "Download/a.jpg", "1", "DCIM/a.jpg", "9").equals("DCIM/a.jpg") && garde(0, "Android/media/com.whatsapp/a.jpg", "1", "Download/a.jpg", "1").startsWith("Android") && garde(0, "Android/media/com.whatsapp/a.jpg", "1", "Download/Papiers/a.jpg", "1").startsWith("Download"));
            v("nom de copie", garde(0, "Download/a (1).jpg", "1", "Download/a.jpg", "2").equals("Download/a.jpg") && Copies.nomDeCopie("x/a - Copie.pdf") && !Copies.nomDeCopie("x/Photocopie.pdf") && !Copies.nomDeCopie("x/IMG_2024.jpg"));
            v("règles de date", garde(1, "DCIM/a", "1", "Download/a", "2").equals("Download/a") && garde(2, "DCIM/a", "2", "Download/a", "1").equals("Download/a") && garde(1, "Download/a", "2", "DCIM/a", "2").equals("DCIM/a"));
            java.util.List<String> dcim = java.util.List.of("DCIM/a.jpg"); String d = "Download/a (1).jpg"; long m = t + 5000;
            v("sans gardé : refus", Copies.ecarter(b, d, k, m, java.util.List.of(), t) == null); v("gardé absent : refus", Copies.ecarter(b, d, k, m, java.util.List.of("DCIM/rien.jpg"), t) == null);
            v("gardé différent : refus", Copies.ecarter(b, d, k, m, java.util.List.of("DCIM/presque.jpg"), t) == null); v("lui-même : refus", Copies.ecarter(b, d, k, m, java.util.List.of(d), t) == null);
            v("fichier changé : refus", Copies.ecarter(b, d, k, m + 1, dcim, t) == null); v("hors limites : refus", Copies.ecarter(b, "DCIM/../Download/a (1).jpg", k, m, dcim, t) == null && Copies.ecarter(b, "Ringtones/s.mp3", k, t, java.util.List.of("Music/s.mp3"), t) == null);
            v("rien n'a bougé", new java.io.File(b, d).exists());
            String c = Copies.ecarter(b, d, k, m, dcim, t);
            v("à la corbeille : " + c, "Download/.trashed-1702592000-a (1).jpg".equals(c) && !new java.io.File(b, d).exists() && new java.io.File(b, c).exists() && new java.io.File(b, "DCIM/a.jpg").exists());
            v("remise refusée ailleurs", !Copies.remettre(b, c, "Download/b.jpg") && !Copies.remettre(b, "DCIM/autre.jpg", "DCIM/b.jpg"));
            ecrire(b, d, 7, 10, t); v("remise sans écraser", !Copies.remettre(b, c, d)); java.nio.file.Files.delete(new java.io.File(b, d).toPath());
            v("remis en place", Copies.remettre(b, c, d) && new java.io.File(b, d).length() == k);
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }

    private static long le(int jour, int heure) { java.util.Calendar c = java.util.Calendar.getInstance(); c.clear(); c.set(2027, java.util.Calendar.JANUARY, jour, heure, 30); return c.getTimeInMillis(); }
    private static boolean du(long dernier, long ref, long t, int jour, int heure) { java.util.Calendar c = java.util.Calendar.getInstance(); c.setTimeInMillis(t); return Rythme.aFaire(true, dernier, ref, t, jour, heure, c.get(java.util.Calendar.DAY_OF_WEEK), c.get(java.util.Calendar.HOUR_OF_DAY)); }
    private static void rythme() {      // le 3 janvier 2027 est un dimanche
        int dim = java.util.Calendar.SUNDAY, sam = java.util.Calendar.SATURDAY; long d = le(3, 3);
        v("jamais avant un premier nettoyage", !du(0, d, le(30, 3), dim, 2) && !du(0, d, le(1, 3), 0, 2)); v("coupé", !Rythme.aFaire(false, d, d, le(30, 3), dim, 2, dim, 3)); v("horloge reculée", du(d, d, le(1, 14), dim, 2));
        v("dimanche suivant", du(d, d, le(10, 2), dim, 2)); v("dimanche trop tôt", !du(d, d, le(10, 1), dim, 2)); v("dimanche fin du créneau", du(d, d, le(10, 6), dim, 2) && du(d, d, le(10, 7), dim, 2)); v("créneau manqué : rattrapé le jour même, puis plus rien avant dimanche", du(d, d, le(10, 14), dim, 2) && du(d, d, le(11, 14), dim, 2) && !du(le(10, 14), d, le(16, 14), dim, 2) && du(le(10, 14), d, le(17, 3), dim, 2)); v("activé après le créneau : semaine suivante", !du(d, le(10, 12), le(10, 14), dim, 2)); v("pas le samedi", !du(d, d, le(9, 3), dim, 2));
        v("nettoyé la veille : on attend", !du(le(9, 20), d, le(10, 3), dim, 2)); v("minuit passé, samedi 23 h", du(d, d, le(10, 1), sam, 23) && du(d, d, le(9, 23), sam, 23) && !du(d, d, le(9, 1), sam, 23));
        v("peu importe", !du(d, d, le(8, 3), 0, 2) && du(d, d, le(10, 3), 0, 2)); v("retard : autre jour", du(d, d, le(13, 3), dim, 2) && du(d, d, le(13, 14), dim, 2)); v("gros retard : toute heure", du(d, d, le(15, 14), dim, 2));
        v("réactivé : pas en pleine journée", !du(d, le(29, 10), le(29, 14), dim, 2)); v("prochain", Rythme.prochain(true, d, d, le(4, 12), dim, 2) == le(10, 2) - 30 * 60_000L); v("prochain inconnu", Rythme.prochain(true, 0, 0, d, dim, 2) == 0);
        int s = Rythme.EN_SEMAINE; v("en semaine", du(d, d, le(11, 10), s, 9) && !du(d, d, le(10, 10), s, 9) && du(d, d, le(11, 14), s, 9) && !du(d, d, le(11, 8), s, 9) && !du(le(4, 11), 0, le(8, 10), s, 9) && du(le(4, 11), 0, le(11, 10), s, 9));
        v("semaine jamais le week-end avant 10 jours", !du(le(2, 10), 0, le(9, 10), s, 9) && !du(le(2, 10), 0, le(10, 10), s, 9) && du(le(2, 10), 0, le(11, 10), s, 9));
        v("rappel", Rythme.rappeler(true, d, d + 15 * Regles.JOUR, 9) && !Rythme.rappeler(true, d, d + 15 * Regles.JOUR, 8) && !Rythme.rappeler(true, d, d + 15 * Regles.JOUR, 19) && !Rythme.rappeler(true, d, d + 14 * Regles.JOUR, 12) && !Rythme.rappeler(false, d, d + 20 * Regles.JOUR, 12) && Rythme.rappeler(true, d, d - Regles.JOUR, 12));
        long h = Rythme.HEURE; v("écran allumé", Rythme.patienter(true, d, d + 5 * h) && !Rythme.patienter(false, d, d + 5 * h) && !Rythme.patienter(true, d, d + 24 * h));
        v("échecs répétés", !Rythme.insister(2, d, 0, d + 9 * h) && !Rythme.insister(3, d, 0, d + 2 * h) && Rythme.insister(3, d, 0, d + 3 * h) && !Rythme.insister(9, d, d + 3 * h, d + 9 * h) && Rythme.insister(80, d, d + 3 * h, d + 80 * h));
        long J = Regles.JOUR; v("appli oubliée", Oubli.ancienne(d, d - 9 * J, d + 90 * J) && !Oubli.ancienne(d, 0, d + 89 * J) && !Oubli.ancienne(0, d, d + 5 * J) && !Oubli.ancienne(0, 0, d)); v("depuis", Oubli.depuis(d, d + 100 * J).equals("3 mois") && Oubli.depuis(d, d + 400 * J).equals("un an") && Oubli.depuis(d, d + 800 * J).equals("2 ans"));
        v("date fausse", Oubli.phrase(false, 1, d).equals("aucune ouverture connue") && Oubli.phrase(false, d, d + 100 * J).equals("pas ouverte depuis 3 mois") && Oubli.phrase(true, d, d).equals("archivée depuis peu"));
        v("conseil", Oubli.conseil("messagerie", false).contains("conversations") && Oubli.conseil(null, true).contains("Remettre") && !Oubli.conseil(null, false).contains("Attention"));
        v("batterie", Rythme.batterieSuffit(30, false, 30) && !Rythme.batterieSuffit(29, false, 30) && Rythme.batterieSuffit(5, true, 30));
    }
    private static void parts() {
        java.util.List<Calcul.Cache> l = new java.util.ArrayList<>(); long[][] x = {{594, 1200}, {576, 700}, {529, 1200}, {449, 300}, {60, 1200}, {2, 600}, {700, 1200}};
        for (int i = 0; i < x.length; i++) { Calcul.Cache c = new Calcul.Cache(i, x[i][0] * Calcul.MO + 7, x[i][1] * Calcul.MO); c.paquets.add(i == 4 ? "ignoree" : "p" + i); l.add(c); }
        for (long g : new long[] {Calcul.GO, 0, 2 * Calcul.GO, 3 * Calcul.GO}) {
            Calcul.Plan p = Calcul.plan(l, "ignoree"::equals, g); java.util.Map<Calcul.Cache, Long> r = Calcul.parts(l, "ignoree"::equals, p); long s = 0, avant = Long.MAX_VALUE; boolean bon = true;
            for (java.util.Map.Entry<Calcul.Cache, Long> e : r.entrySet()) { s += e.getValue(); bon &= e.getValue() > 0 && e.getValue() <= e.getKey().taille && e.getValue() <= avant && !e.getKey().paquets.contains("ignoree"); avant = e.getValue(); }
            v("parts : somme exacte, garder " + g, s == p.liberer && bon && (p.liberer > 0) == !r.isEmpty());
        }
    }

    private static void refus() {
        long M = Calcul.MO; v("Yandex : refus vu", Calcul.refus(202 * M, 202 * M, 135 * M, 0.35) == 202 * M); v("YouTube : vidé", Calcul.refus(702 * M, 31 * M, 90 * M, 0.34) == 0); v("juste au-dessus : pas un refus", Calcul.refus(100 * M, 95 * M, 270 * M, 0.34) == 0); v("rien descendu : on ne sait pas", Calcul.refus(202 * M, 202 * M, 135 * M, Double.MAX_VALUE) == 0);
        Calcul.Cache a = new Calcul.Cache(1, 600 * M, 100 * M), b = new Calcul.Cache(2, 500 * M, 100 * M), i = new Calcul.Cache(3, 30 * M, 100 * M); a.paquets.add("a"); b.paquets.add("b"); i.paquets.add("ignoree"); b.fixe = 450 * M; java.util.List<Calcul.Cache> l = java.util.List.of(a, b, i);
        Calcul.Plan p = Calcul.plan(l, "ignoree"::equals, 0); v("refus retiré du chiffre", Math.abs(p.liberer - (600 - 34.5 + 50) * M) < M); v("somme avec refus", Calcul.parts(l, "ignoree"::equals, p).values().stream().mapToLong(x -> x).sum() == p.liberer);
        v("preuve : YouTube vidé", Calcul.prouve(702 * M, 31 * M, 90 * M, 0.34)); v("preuve : Yandex non", !Calcul.prouve(202 * M, 202 * M, 135 * M, 0.35)); v("preuve : niveau non connu", !Calcul.prouve(500 * M, 480 * M, 100 * M, Double.MAX_VALUE)); v("preuve : grande appli ramenée au niveau", Calcul.prouve(1157 * M, 690 * M, 1175 * M, 0.45));
        a.prouve = true; long s = Calcul.sur(Calcul.parts(l, "ignoree"::equals, p)); v("part sûre : une seule appli", Math.abs(s - 565.5 * M) < 2 * M); a.prouve = false; v("rien de prouvé", Calcul.sur(Calcul.parts(l, "ignoree"::equals, p)) == 0);
        v("annonce fiable", Calcul.annonce(900 * M, 1000 * M)[1].startsWith("environ")); v("annonce au maximum", Calcul.annonce(0, 2057 * M)[1].endsWith("au maximum")); String[] d = Calcul.annonce(1122 * M, 2057 * M); v("annonce S25 : " + d[0] + " " + d[1], d[0].equals("1,1 Go") && d[1].endsWith("jusqu'à 2,1 Go"));
        v("jamais plus que le vidable", Calcul.parts(l, "ignoree"::equals, p).get(b) <= 50 * M + 1); v("retenu par l'appli ignorée", Math.abs(p.retenu() - 34.5 * M) < M);
    }
}
