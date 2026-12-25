# Third-party notices

LogScoped is AGPL-3.0. This file inventories dependencies packaged in the app;
JUnit and Gradle plugins are build/test tools and are not shipped in the APK.

| Component | Version/source | License |
|---|---|---|
| AndroidX Compose runtime, UI, graphics, Material 3, Material icons | Compose BOM 2025.10.01 | Apache-2.0 |
| AndroidX Activity Compose | 1.12.1 | Apache-2.0 |
| AndroidX Room runtime, KTX, compiler output | 2.7.2 | Apache-2.0 |
| AndroidX WorkManager runtime KTX | 2.10.5 | Apache-2.0 |
| Kotlin standard library and coroutines (transitive) | Resolved by the pinned Android/Kotlin plugins | Apache-2.0 |
| Shizuku API and provider | 13.1.5 | MIT |

Apache-2.0 is reproduced in `licenses/Apache-2.0.txt`. The Shizuku MIT notice is
reproduced in `licenses/Shizuku-MIT.txt`. AndroidX and Kotlin project notices:
https://developer.android.com/jetpack/androidx and https://github.com/JetBrains/kotlin .
Shizuku source: https://github.com/RikkaApps/Shizuku-API .

No LogFox implementation code, regular expressions, resources, icons, fonts, or
other assets are included. LogScoped is an independent implementation inspired
by the design conventions of HAT, the owner's other app. It contains no HAT
source code, and no private HAT design documents are included.
