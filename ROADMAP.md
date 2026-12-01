# Feuille de route — pilmil-core

> Dernière mise à jour : décembre 2026. Décision d'architecture : [docs/IPHONE_ET_MUTUALISATION.md](docs/IPHONE_ET_MUTUALISATION.md).

## 1. Rôle du socle commun
`pilmil-core` reste volontairement un **petit noyau stable** (pas de design system unique imposé aux applis) centré sur :
- `core-platform` : coffre-fort de sauvegarde locale chiffrée `.pilmil` (`BackupVault`, AES-256-GCM + PBKDF2, implémentations interopérables `AndroidBackupVault` et `IosBackupVault`) et retour haptique multiplateforme (`HapticFeedback`).
- `core-designsystem` : tokens de base et composants optionnels (`PilmilSwipeableCard`).

## 2. État livré
- `IosBackupVault` (`iosMain`, via `CommonCrypto`, aligné avec `AndroidBackupVault` sur `AAD = MAGIC + VERSION`) et vecteurs de test d'interopérabilité `.pilmil` v1 (`PilmilV1FormatTest`, `AndroidBackupVaultV1VectorsTest`, `IosBackupVaultTest`).
- `IosHapticFeedback.kt` présent dans `core-platform/src/iosMain`.
- Intégration par sous-module Git présente dans les 7 dépôts applicatifs (`esquisse`, `fredonne`, `lunaison`, `respire`, `sauve`, `sillon`, `sommelle`).

## 3. Qualité de code & CI
- `testDebugUnitTest`, `lintDebug`, `detekt` et `assembleDebug` exécutés en CI sur Linux.
- Job CI `ios` (`macos-15`) configuré pour exécuter `:core-platform:iosSimulatorArm64Test` et `:core-designsystem:compileKotlinIosSimulatorArm64`.
- Couverture Kover configurée.
