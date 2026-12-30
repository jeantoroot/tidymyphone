package perso.nettoyage;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Applis protégées d'office : celles où une surprise coûterait cher. Aucune dépendance Android. */
final class Regles {
    private Regles() {}

    private static final Map<String, String> DEBUTS = new LinkedHashMap<>();
    private static void ajoute(String motif, String... debuts) { for (String d : debuts) DEBUTS.put(d, motif); }
    static {
        ajoute("outil de nettoyage", "io.github.jeantoroot.tidymyphone", "moe.shizuku.privileged.api");
        ajoute("contenu hors ligne", "org.kiwix", "app.organicmaps", "com.google.ai.edge.gallery");
        ajoute("banque ou paiement", "fr.creditagricole", "com.caisseepargne", "com.caisse.epargne", "fr.banquepopulaire", "com.cic", "com.cm_prod", "com.creditmutuel", "net.bnpparibas",
            "com.bnpp", "mobi.societegenerale", "com.societegenerale", "com.boursorama", "fr.lcl", "com.fortuneo", "com.ing.", "com.revolut", "de.number26", "com.paypal", "com.transferwise",
            "com.lydia", "com.sumeria", "com.hellobank", "fr.hellobank", "com.monabanq", "fr.laposte.lapostemobile.banque", "com.fullsix.android.labanquepostale", "fr.bred", "com.qonto",
            "com.google.android.apps.walletnfcrel", "com.samsung.android.spay", "com.samsung.android.spaymini", "com.samsung.android.samsungpay", "ch.postfinance", "com.ubs", "ch.twint", "ch.raiffeisen", "ch.bkb", "ch.blkb",
            "com.alma", "com.klarna", "com.edenred", "hr.lunc", "com.swile", "com.coinbase", "com.binance", "piuk.blockchain", "com.kraken", "com.ledger");
        ajoute("mots de passe ou codes", "com.x8bit.bitwarden", "com.bitwarden", "com.onepassword", "com.agilebits", "com.lastpass", "com.dashlane", "proton.android.pass", "me.proton.pass",
            "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.authy", "com.beemdevelopment.aegis", "io.ente.auth", "keepass2android", "com.kunzisoft.keepass",
            "com.samsung.android.samsungpass", "com.duosecurity", "com.okta");
        ajoute("santé", "com.sec.android.app.shealth", "com.samsung.android.shealth", "com.samsung.android.wear.shealth", "com.google.android.apps.healthdata", "com.google.android.healthconnect",
            "fr.doctolib", "com.doctolib", "fr.cnam", "fr.ameli", "com.medtronic", "com.abbott", "com.dexcom", "com.cuboai", "com.withings");
        ajoute("administration", "fr.gouv", "fr.dgfip", "fr.franceconnect", "fr.laposte.idn", "fr.laposte.digiposte", "fr.caf", "ch.admin");
        ajoute("messagerie", "com.whatsapp", "org.telegram", "org.thunderdog.challegram", "org.thoughtcrime.securesms", "com.facebook.orca", "com.facebook.mlite", "ch.threema", "com.viber",
            "com.skype", "com.discord", "com.wire", "im.vector", "network.loki");
        ajoute("composant Android", "com.android.providers", "com.google.android.providers", "com.samsung.android.providers", "com.android.externalstorage", "com.android.systemui", "com.android.settings",
            "com.samsung.android.scloud", "com.sec.android.easyMover");
    }

    // SMS, courrier et services Google ne sont pas protégés : ni messages ni comptes dans leur cache, et les protéger bloquerait
    // une grande part du nettoyage (mesuré : 1 Go bloqué par 28 Mo des services Google).

    /** Un mot entier du nom de paquet suffit : mieux vaut protéger une appli de trop. */
    private static final Map<String, String> MOTS = Map.ofEntries(
        Map.entry("bank", "banque ou paiement"), Map.entry("banque", "banque ou paiement"), Map.entry("banking", "banque ou paiement"), Map.entry("wallet", "banque ou paiement"),
        Map.entry("authenticator", "mots de passe ou codes"), Map.entry("password", "mots de passe ou codes"), Map.entry("passwords", "mots de passe ou codes"), Map.entry("otp", "mots de passe ou codes"),
        Map.entry("health", "santé"), Map.entry("sante", "santé"), Map.entry("medical", "santé"), Map.entry("backup", "sauvegarde"), Map.entry("sauvegarde", "sauvegarde"));

    /** Raison de la protection d'office, ou null. « roles » : clavier, accueil, téléphone et accessibilité en service sur ce téléphone. */
    static String protection(String paquet, Set<String> roles) {
        if (roles.contains(paquet)) return "utilisée par Android";
        for (Map.Entry<String, String> e : DEBUTS.entrySet()) {
            String d = e.getKey();
            if (paquet.startsWith(d) && (d.endsWith(".") || paquet.length() == d.length() || !Character.isLetterOrDigit(paquet.charAt(d.length())) || d.indexOf('.') == d.lastIndexOf('.'))) return e.getValue();
        }
        for (String mot : paquet.toLowerCase(Locale.ROOT).split("[._]")) { String m = MOTS.get(mot); if (m != null) return m; }
        return null;
    }

    /** Protégée ou non, choix à la main compris : il l'emporte toujours. */
    static boolean ignoree(String paquet, Set<String> roles, Set<String> ignorees, Set<String> autorisees) {
        if (ignorees.contains(paquet)) return true;
        return !autorisees.contains(paquet) && protection(paquet, roles) != null;
    }

    /** « stockage » : dossier au nom d'une appli, posé à la racine du stockage partagé. */
    static final List<String> RACINES = List.of("data", "media", "obb", "stockage");

    static String dossier(String racine, String paquet) { return "stockage".equals(racine) ? paquet : "Android/" + racine + "/" + paquet; }

    static boolean nomDePaquet(String s) { return s != null && s.length() <= 255 && s.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"); }

    /** À la racine, chacun peut créer un dossier : seul un vrai nom d'appli compte, et aucune appli installée ne doit s'en réclamer (com.tencent sert à com.tencent.mm). */
    static boolean resteRacine(String s, Set<String> connus) {
        return nomDePaquet(s) && s.matches("(com|org|net|io|app|fr|de|me|cn|jp|kr|ru|uk|eu|ch|it|tv|air)\\..+") && !connus.contains(s) && connus.stream().noneMatch(c -> c.startsWith(s + ".") || s.startsWith(c + "."));
    }

    private static final Set<String>
        SURS = Set.of("heic", "heif", "dng", "raw", "mov", "3gp", "amr", "opus", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "rtf", "csv", "epub", "vcf", "ics", "gpx", "kml", "kmz", "bak", "backup", "sav", "save", "p12", "key", "kdbx"),
        MEDIAS = Set.of("jpg", "jpeg", "png", "webp", "gif", "mp4", "mkv", "webm", "avi", "mp3", "m4a", "aac", "ogg", "wav", "flac", "txt", "rar", "7z"),
        TECHNIQUES = Set.of("zip", "tar", "gz", "db", "sqlite", "json", "xml"),
        JETABLES = Set.of("tmp", "temp", "log", "logs", "crash", "crashes", "crashlytics", "analytics", "ads", "unityads", "thumbnails", ".thumbnails", "thumbs"),
        RESSOURCES = Set.of("assets", "res", "resources", "textures", "sounds", "sfx", "bgm", "bundle", "bundles", "assetbundles", "il2cpp", "unity", "sprites", "stickers", "emoji", "emojis", "fonts", "theme", "themes", "icons", "splash", "banners"),
        A_SOI = Set.of("pictures", "dcim", "camera", "movies", "music", "documents", "download", "downloads", "recordings", "photos", "videos"),
        GARDES = Set.of("save", "saves", "saved", "savegame", "savegames", "savedata", "gamesave", "backup", "backups", "sauvegarde", "sauvegardes", "export", "exports", "note", "notes"),
        BANALS = Set.of("log", "logs", "license", "licenses", "licence", "readme", "config", "version", "debug", "crash");

    /** Vrai pour un fichier que quelqu'un pourrait regretter : photo, son, document, note, sauvegarde. L'endroit compte autant que le nom : une image dans un cache n'est à personne. */
    static boolean personnel(String racine, String chemin) {
        if ("obb".equals(racine)) return false;                                   // éléments de jeu, téléchargés avec l'appli
        String[] p = chemin.toLowerCase(Locale.ROOT).split("/"); String n = p[p.length - 1]; int k = n.lastIndexOf('.'); String x = k < 0 ? "" : n.substring(k + 1);
        boolean aSoi = "media".equals(racine) || "stockage".equals(racine), garde = false, ressource = false;
        for (int i = 0; i < p.length - 1; i++) {
            if (JETABLES.contains(p[i]) || p[i].startsWith("cache") || p[i].endsWith("cache")) return false;
            aSoi |= A_SOI.contains(p[i]); garde |= GARDES.contains(p[i]); ressource |= RESSOURCES.contains(p[i]);
        }
        if (x.equals("log") || x.equals("tmp") || n.equals(".nomedia")) return false;
        List<String> mots = List.of(n.split("[^\\p{L}]+"));
        if (garde || SURS.contains(x) || x.startsWith("crypt") || mots.stream().anyMatch(GARDES::contains)) return true;
        if (x.equals("txt") && mots.stream().anyMatch(BANALS::contains)) return false;
        return MEDIAS.contains(x) && (aSoi || !ressource) || TECHNIQUES.contains(x) && aSoi;
    }

    static final long JOUR = 86_400_000L;

    /** Pour ces applis, même un fichier sans nom parlant peut compter. */
    private static final Set<String> DELICATES = Set.of("messagerie", "mots de passe ou codes", "sauvegarde", "contenu hors ligne", "composant Android", "outil de nettoyage");

    /** Raison de laisser le choix à la main pour ce reste, ou null s'il part seul. */
    static String doute(String paquet, int fichiers, int personnels, boolean complet) {
        if (!complet) return "contenu illisible en partie";
        if (fichiers == 0) return null;
        String m = protection(paquet, Set.of()); if (m != null && DELICATES.contains(m)) return "appli sensible (" + m + ")";
        return personnels == 0 ? null : personnels == 1 ? "contient un fichier qui peut être personnel" : "contient " + personnels + " fichiers qui peuvent être personnels";
    }
}
