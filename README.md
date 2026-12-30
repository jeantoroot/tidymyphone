<img src="icone.svg" width="96" alt="">

# TidyMyPhone

Une petite appli Android, gratuite et sans publicité, qui fait de la place sur le téléphone sans toucher à tes comptes.
*A small, ad-free Android cleaner (interface in French). It clears app caches through Shizuku and never touches accounts or app data.*

## Ce qu'elle fait

- vide les caches des applis, à la main ou une fois par semaine ;
- supprime les restes d'applis désinstallées, et demande ton avis s'ils semblent contenir des photos, des documents ou des sauvegardes ;
- trouve les fichiers d'installation oubliés et les dossiers vides ;
- repère les fichiers en double et les met de côté 30 jours avant leur effacement ;
- garde un historique détaillé de ce qui a été libéré ;
- montre les applis archivées ou pas ouvertes depuis trois mois, et les désinstalle si tu le demandes ;
- peut rappeler de nettoyer tous les 15 jours, si le nettoyage automatique est coupé.

## Ce qu'elle ne fait pas

- Elle n'efface ni les données, ni les cookies, ni les connexions des applis.
- Les banques, messageries, claviers et autres applis sensibles sont ignorés d'office. Tu peux en ajouter.
- Elle n'envoie rien. Internet ne sert qu'à chercher une nouvelle version sur cette page, et cela se coupe dans les réglages.

## Ce qu'il faut

- Android 12 ou plus récent ;
- [Shizuku](https://shizuku.rikka.app/), gratuit, qui donne à l'appli le droit de vider les caches. La visite guidée explique sa mise en route, sans ordinateur.

Avant Android 13, Shizuku ne repart pas seul après un redémarrage : il faut l'ouvrir et toucher « Démarrer ».

## Installer

Télécharge le fichier `.apk` de la [dernière version](https://github.com/jeantoroot/tidymyphone/releases/latest), ouvre-le et accepte l'installation. L'appli prévient ensuite quand une nouvelle version existe. Elle est encore en bêta : les numéros commencent par 0 (les versions 1.0 à 1.2, plus anciennes, datent d'avant ce choix).

Elle a été essayée sur des Galaxy S10, S24 et S25. Ailleurs, elle devrait fonctionner, sans garantie : vérifie la liste avant de nettoyer.

## Construire

`construire.ps1` lance les essais puis construit l'appli, sans Gradle. Il attend un JDK 21 et les outils Android dans `C:\Tools` ; adapte les chemins en tête du fichier. Une clé de signature est créée au premier lancement : elle reste dans `cle`, jamais publiée.

## Bibliothèque

[API de Shizuku](https://github.com/RikkaApps/Shizuku-API) 13.1.5, de RikkaApps.

## Licence

[MIT](LICENSE) : tu peux réutiliser et modifier ce code, en gardant la mention de l'auteur. La bibliothèque Shizuku a sa propre licence MIT, dans `bibliotheques`.
