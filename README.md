# Pilmil Core (Kotlin Multiplatform)

`pilmil-core` is the shared Android and iOS infrastructure library used by Pilmil Studio's public-interest apps, including Sauve, Sommelle, Lunaison, Respire, Sillon and Fredonne.

It is fully offline, declares no network permission, includes no telemetry, and is distributed under the Mozilla Public License 2.0 (MPL-2.0).

## Scope and structure

Application-specific business rules and data models stay in their respective repositories. This project contains only cross-app building blocks:

```text
pilmil-core/
├── core-platform/        # KMP hardware abstractions and interfaces
│   ├── haptic/           # Haptic feedback (Android Vibrator / iOS Taptic Engine)
│   ├── audio/            # Local audio guidance, without network access
│   └── storage/          # Encryption and secure storage (Keystore / Keychain)
└── core-designsystem/    # Compose Multiplatform design system
    ├── tokens/           # Colors, spacing and typography
    └── components/       # Shared interactive UI components
```

## Encrypted backups (`.pilmil` v1)

`AndroidBackupVault` encrypts a backup using a passphrase (PBKDF2 and AES-256-GCM) and stores it in a `.pilmil` container. See the `AndroidBackupVault` KDoc for the format, parameters and limitations.

## Android permissions

`core-platform` declares `android.permission.VIBRATE` in its `AndroidManifest.xml`; this permission is merged into consuming applications.

## Android and iOS portability

- `commonMain` has no Android coupling: no `Context` or `SharedPreferences`.
- Shared interfaces have native implementations in `androidMain` and `iosMain`.
- Compose Multiplatform components can be reused on Android and iOS.
- See [iPhone support and code sharing](docs/IPHONE_ET_MUTUALISATION.md) for the approach and app-by-app status.

## License

Distributed under the [Mozilla Public License 2.0](LICENSE) (MPL-2.0).
