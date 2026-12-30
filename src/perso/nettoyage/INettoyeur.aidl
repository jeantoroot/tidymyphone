package perso.nettoyage;

import android.os.ParcelFileDescriptor;

/** Dialogue entre l'appli et sa partie lancée par Shizuku. Tout passe en JSON. */
interface INettoyeur {
    void destroy() = 16777114;          // numéro imposé par Shizuku
    void interrompre() = 1;
    String analyser() = 2;
    String nettoyer(String ordre) = 3;
    String doublons() = 4;
    String ecarter(String ordre) = 5;
    String remettre(String ordre) = 6;
    ParcelFileDescriptor ouvrir(String chemin) = 7;
    String contenu(String paquet) = 8;
    String relance() = 9;
    String usage() = 10;
    String tailles(String uids) = 11;
    String desinstaller(String paquet) = 12;
    String retablir(String paquet) = 13;
}
