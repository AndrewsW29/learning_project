# Frontend scaffold review (task T001)

The three frontend folders hold code from other projects (a banking app and a marketplace app). Nothing has been deleted. Approve or change each decision below before any task removes files.

| Folder | What is there | Reusable for Gym | Recommendation |
|---|---|---|---|
| `angular-gym` | Angular 20, package name `bank-angular`; features `accounts`, `clients`, `home`, `movements`, `report`; core `api`, `error`, `i18n`, `models`, `state`; Tailwind, Material, Karma | Build setup, Tailwind, Karma config, `core/error` and `core/state` patterns | **Keep the tooling, rename the package to `angular-gym`, replace the bank features** with gym features (T010). |
| `ios-gym/BankMobile` | Swift package `BankCore`, XcodeGen `project.yml`, SwiftLint, UI tests for bank flows | SwiftLint config, XcodeGen layout, API client and ViewState test patterns | **Keep as reference, create new `GymApp/`** (T011); delete `BankMobile` after approval. |
| `ios-gym/sale` | Xcode project for a marketplace ("sale") app | Design-system and component ideas only | **Delete after approval.** |
| `android-gym` | Gradle project named `Banco`, package `com.bank.mobile`, Compose, Retrofit, Kotlin serialization | Version catalog, Compose and Retrofit setup, test layout | **Keep the Gradle setup, rename** root to `GymAndroid` and package to `com.gym.app` (T012), remove bank code. |

Decisions needed:
1. Delete `ios-gym/sale` and `ios-gym/BankMobile` once `GymApp/` exists? (recommended: yes)
2. Rename the Angular package and Android package as above? (recommended: yes)

## Outcome (2026-12-13)

The decisions above were applied. Nothing was deleted: the repo is not under git, so unrelated code was **moved** to `frontend/_archive/` and can be removed once you are sure.

| Was | Now |
|---|---|
| `ios-gym/sale` (marketplace app) | moved to `_archive/ios-sale` |
| `ios-gym/BankMobile` (banking app) | moved to `_archive/ios-BankMobile`; new project `ios-gym/GymApp` (XcodeGen, SwiftUI, iOS 17) |
| `android-gym` sources `com.bank.mobile` (did not compile: referenced missing `BankApp` and `Validators`) | moved to `_archive/android-bank-sources`; project renamed `GymAndroid`, package `com.gym.app`, new shell |
| `angular-gym` package `bank-angular` | renamed `angular-gym` everywhere (package, project, Docker, CI, component title); the bank screens, services, Spanish text and old shell were moved to `_archive/angular-bank`, and replaced by the gym shell, sign-in and shared UI |

To remove the archive for good: `rm -rf frontend/_archive`.
