# Teste puis construit l'appli. Usage : powershell -File construire.ps1
# Résultat : sortie\nettoyage.apk. Aucun Gradle. Une seule bibliothèque : l'API officielle de Shizuku (dossier bibliotheques).
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$env:JAVA_HOME = 'C:\Tools\jdk-21'
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
$bt = 'C:\Tools\android-sdk\build-tools\37.0.0'
$android = 'C:\Tools\android-sdk\platforms\android-37.0\android.jar'
function Test-Etape($nom) { if ($LASTEXITCODE -ne 0) { throw "Echec : $nom" } }

# Un dossier de travail neuf par construction, dans le dossier temporaire de Windows
$t = Join-Path ([IO.Path]::GetTempPath()) ('nettoyage-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
foreach ($d in 'tests', 'gen', 'classes', 'dex', 'lib') { New-Item -ItemType Directory -Force "$t\$d" | Out-Null }
New-Item -ItemType Directory -Force sortie, cle | Out-Null

javac -encoding UTF-8 -d "$t\tests" src\perso\nettoyage\Regles.java src\perso\nettoyage\Calcul.java src\perso\nettoyage\Rythme.java src\perso\nettoyage\Conseil.java src\perso\nettoyage\Vides.java src\perso\nettoyage\Oubli.java src\perso\nettoyage\Copies.java src\perso\nettoyage\Version.java test\Tests.java; Test-Etape 'compilation des tests'
java '-Dstdout.encoding=UTF-8' -cp "$t\tests" perso.nettoyage.Tests @args; Test-Etape 'tests'

& "$bt\aapt2.exe" compile --dir res -o "$t\res.zip"; Test-Etape 'ressources'
& "$bt\aapt2.exe" link -o "$t\base.apk" -I $android --manifest AndroidManifest.xml --java "$t\gen" --custom-package perso.nettoyage "$t\res.zip"; Test-Etape 'assemblage'
# Bibliothèque Shizuku : empreintes relevées sur Maven Central le 27/12/2026
$empreintes = @{ api = '1f760c56493bdbc01462930e75bb325033b36fe2'; provider = '4135b99cae9362fe2f63380230d04a9bcba9be3f'; shared = '8c4e73ce466cd27aff10565d2ec49809c258f974'; aidl = '457504c277d796adea698b80b4e765f98dd0799a' }
Add-Type -AssemblyName System.IO.Compression.FileSystem
$libs = @(foreach ($n in $empreintes.Keys) {
    $aar = "$PSScriptRoot\bibliotheques\origine\$n-13.1.5.aar"
    if ((Get-FileHash $aar -Algorithm SHA1).Hash -ne $empreintes[$n]) { throw "Bibliotheque modifiee : $n" }
    $z = [IO.Compression.ZipFile]::OpenRead($aar); try { [IO.Compression.ZipFileExtensions]::ExtractToFile($z.GetEntry('classes.jar'), "$t\lib\$n.jar") } finally { $z.Dispose() }
    "$t\lib\$n.jar"
})
& "$bt\aidl.exe" "-p$(Split-Path $android)\framework.aidl" -Isrc "-o$t\gen" src\perso\nettoyage\INettoyeur.aidl; Test-Etape 'dialogue Shizuku'
$src = @(Get-ChildItem src, "$t\gen" -Recurse -Filter *.java | ForEach-Object FullName)
javac -encoding UTF-8 --release 17 -Xlint:-options -cp "$android;$($libs -join ';')" -d "$t\classes" $src; Test-Etape 'compilation'
jar --create --file "$t\classes.jar" -C "$t\classes" .; Test-Etape 'regroupement'
& "$bt\d8.bat" --release --min-api 31 --lib $android --output "$t\dex" "$t\classes.jar" $libs; Test-Etape 'conversion Android'
jar --update --no-manifest --file "$t\base.apk" -C "$t\dex" classes.dex; Test-Etape 'ajout du code'
& "$bt\zipalign.exe" -f -p 4 "$t\base.apk" "$t\aligne.apk"; Test-Etape 'alignement'

# Clé de signature : à conserver, elle seule permet de mettre à jour l'appli sans la réinstaller
if (-not (Test-Path cle\nettoyage.p12)) {
    $o = New-Object byte[] 24; $r = [Security.Cryptography.RandomNumberGenerator]::Create(); $r.GetBytes($o)
    [IO.File]::WriteAllText("$PSScriptRoot\cle\mot-de-passe.txt", ([BitConverter]::ToString($o) -replace '-', ''))
    keytool -genkeypair -keystore cle\nettoyage.p12 -storetype PKCS12 -storepass:file cle\mot-de-passe.txt -alias nettoyage -keyalg RSA -keysize 4096 -validity 20000 -dname 'CN=Nettoyage personnel'; Test-Etape 'cle'
}
& "$bt\apksigner.bat" sign --ks cle\nettoyage.p12 --ks-key-alias nettoyage --ks-pass file:cle\mot-de-passe.txt --out sortie\nettoyage.apk "$t\aligne.apk"; Test-Etape 'signature'
& "$bt\apksigner.bat" verify --min-sdk-version 31 sortie\nettoyage.apk; Test-Etape 'verification'
# Contrôle : exactement ces permissions
$infos = & "$bt\aapt2.exe" dump badging sortie\nettoyage.apk; Test-Etape 'lecture'
$perm = @($infos | Select-String "^uses-permission.*name='([^']+)'" | ForEach-Object { $_.Matches[0].Groups[1].Value })
if (Compare-Object $perm @('moe.shizuku.manager.permission.API_V23', 'android.permission.QUERY_ALL_PACKAGES', 'android.permission.RECEIVE_BOOT_COMPLETED', 'android.permission.POST_NOTIFICATIONS', 'android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS', 'android.permission.INTERNET', 'android.permission.ACCESS_NETWORK_STATE', 'android.permission.REQUEST_INSTALL_PACKAGES', 'io.github.jeantoroot.tidymyphone.INTERNE', 'android.permission.PACKAGE_USAGE_STATS')) { throw "Permissions inattendues : $perm" }
$cible = [int](($infos | Select-String "targetSdkVersion:'(\d+)'").Matches[0].Groups[1].Value); if ($cible -gt 37) { throw "Version visee trop recente : $cible" }
"Permissions : $($perm -join ', ') ; version visee : $cible"
Get-Item sortie\nettoyage.apk | Select-Object Name, Length
