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

    /**
     * SMS, courrier et services Google : ni messages ni comptes dans leur cache, qui se vide sans risque, et le protéger bloquerait
     * une grande part du nettoyage (mesuré : 1 Go bloqué par 28 Mo des services Google).
     * Seuls leurs éventuels restes demandent un choix à la main.
     */
    private static final List<String> COURRIER = List.of("com.google.android.gms", "app.revanced.android.gms", "app.morphe.android.gms", "com.google.android.gsf", "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.google.android.gm", "com.microsoft.office.outlook", "com.samsung.android.email",
        "ch.protonmail", "me.proton.android.mail", "com.fsck.k9", "net.thunderbird");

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

    static final List<String> RACINES = List.of("data", "media", "obb");

    static boolean nomDePaquet(String s) { return s != null && s.length() <= 255 && s.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+"); }

    private static final Set<String> PERSONNELS = Set.of("jpg", "jpeg", "png", "heic", "heif", "webp", "gif", "dng", "raw", "mp4", "mov", "mkv", "3gp", "webm", "avi", "mp3", "m4a", "aac", "opus", "ogg", "wav", "flac",
        "amr", "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "txt", "rtf", "csv", "epub", "vcf", "ics", "gpx", "kml", "zip", "rar", "7z", "tar", "gz", "bak", "backup", "db", "sqlite", "p12", "key", "kdbx");

    /** Vrai pour un fichier que quelqu'un pourrait regretter : photo, son, document, sauvegarde, base chiffrée. */
    static boolean personnel(String fichier) {
        String n = fichier.toLowerCase(Locale.ROOT); int p = n.lastIndexOf('.'); String x = p < 0 ? "" : n.substring(p + 1);
        return PERSONNELS.contains(x) || x.startsWith("crypt");
    }

    static final long JOUR = 86_400_000L;

    /** Raison de laisser le choix à la main pour ce reste, ou null s'il peut partir seul. « vu » : première analyse où il est apparu. */
    static String doute(String racine, String paquet, int personnels, boolean complet, long vu, long maintenant) {
        if (!complet) return "contenu illisible en partie";
        if ("media".equals(racine)) return "dossier de médias";
        if (protection(paquet, Set.of()) != null || COURRIER.stream().anyMatch(paquet::startsWith)) return "appli sensible";
        if (personnels > 0) return personnels == 1 ? "contient un fichier qui peut être personnel" : "contient " + personnels + " fichiers qui peuvent être personnels";
        if (vu <= 0 || maintenant - vu < 7 * JOUR) return "appli absente depuis moins de 7 jours d'analyse";
        return null;
    }
}
