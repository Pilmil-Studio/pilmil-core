# AGENTS.md — pilmil-core

Bibliothèque Kotlin Multiplatform partagée par toutes les applis Pilmil Studio (sous-module `pilmil-core/` de chacune) : coffre de sauvegarde chiffré `.pilmil`, retour haptique, design system. Les règles métier restent dans les dépôts applicatifs.

## Structure

```
core-platform/          BackupVault (Android, iOS), HapticFeedback ; tests commonTest, androidUnitTest et iosTest
core-designsystem/      tokens et composants Compose ; commonTest
docs/, documentation/   décisions d'architecture (IPHONE_ET_MUTUALISATION.md, ARCHITECTURE.md)
marketing/              génération de visuels
```

## Vérification

```sh
./gradlew :core-platform:testDebugUnitTest detekt               # ciblé
./gradlew testDebugUnitTest lintDebug detekt assembleDebug        # comme la CI
```

iOS : `:core-platform:iosSimulatorArm64Test` (CI macOS).

## Règles du dépôt

- Toute modification touche toutes les applis : un changement d'API publique est une tâche dédiée, annoncée dans le `TODO.md` de coordination, rétrocompatible ou accompagnée de la mise à jour des applis.
- Le format `.pilmil` v1 est gelé : les vecteurs de test (PilmilV1FormatTest, AndroidBackupVaultV1VectorsTest, IosBackupVaultTest) ne changent jamais ; l'AAD (MAGIC + VERSION) reste identique sur Android et iOS.
- Compatibilité Kotlin 2.1 sur iOS : pas de `break` ni de `continue` dans une lambda inline.
- Aucune permission réseau, aucune dépendance qui en ajoute.
- Pas de build complet en local : tâche ciblée ci-dessus, sinon la CI.
- Ce dépôt est développé avec l'aide d'agents, et c'est assumé ; l'auteur des commits reste le mainteneur : pas de ligne `Co-Authored-By` ni de signature d'outil dans les commits, le code ou les PR.
- Messages de commit en français : `Domaine : ce qui change`.

## Travail à plusieurs agents

- Une tâche = une branche = un worktree frère (`git worktree add ../<dépôt>-<tâche> -b <type>/<tâche>`). Jamais deux agents dans le même dossier ; personne n'écrit directement sur `main`.
- Si `../.orchestration/<dépôt>/TODO.md` existe (fichier hors git, partagé entre worktrees ; `<dépôt>` = nom du checkout principal), le lire avant de commencer, y réserver sa tâche et son périmètre de fichiers, et ne toucher qu'à ce périmètre.
- Une tâche se termine par la commande de vérification (résultat noté dans `TODO.md`) et un commit sur sa branche ; la fusion dans `main` se fait après relecture.
