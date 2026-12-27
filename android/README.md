# Quotas Android
Portage Java des compteurs de src/codex-usage et src/opencode-go. Aucune passerelle PC. Toucher la carte ouvre les détails et actualise. JobScheduler demande une mise à jour toutes les 30 minutes tant qu’un widget existe. Les accès restent chiffrés via AndroidKeyStore ; les relevés sont locaux. Les API Codex et Go peuvent évoluer.

Compilation locale depuis ce dossier sous Git Bash : `bash build.sh` (JRE Temurin 27, Eclipse ECJ 3.47.0 dans ecj.jar depuis Maven Central, uv, SDK 37.0 et build-tools 37.0.0). Garder le keystore et son mot de passe locaux ~/.android/quotas.* pour signer les mises à jour. Incrémenter versionCode. Ne pas publier les accès de signature.

Test API 37 : installer avec `adb install -r Quotas.apk`, enregistrer une clé Go, épingler, puis `adb shell cmd jobscheduler run -f info.mourey.quotas 71`. Vérifier le relevé et son horodatage sur l’accueil. Pour Codex, valider le code dans le navigateur avec le compte ChatGPT puis revenir à l’application. La demande chiffrée est reprise au retour dans l’application, y compris après redémarrage du processus. Le bouton Vérifier la connexion réutilise le même code.
