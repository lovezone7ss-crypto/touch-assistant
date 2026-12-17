# Touch AI Assistant — Part 1 Backup (`backup_v2_part1`)

- **Backup Location**: `backups/backup_v2_part1/`
- **Previous Immutable Baseline**: `backups/backup_v1_baseline/` (unchanged & verified via SHA-256)
- **Checksums**: `backups/backup_v2_part1/BACKUP_CHECKSUMS.sha256`
- **Verified Build & Test Status**:
  - `compile_applet`: Passed (zero compiler warnings)
  - `./gradlew :app:testDebugUnitTest`: 14 / 14 passed (`ExampleUnitTest` 9/9 + `ExampleRobolectricTest` 5/5)
  - `./gradlew :app:assembleDebug`: Passed (`app/build/outputs/apk/debug/app-debug.apk`)
- **Part 1 Changes Included**:
  - Redesigned `TouchAiOrb` (6 states: `IDLE`, `LISTENING`, `PROCESSING`, `SPEAKING`, `ERROR_OR_OFFLINE`, `BACKGROUND_LISTENING`, crisp Touch AI monogram core, bilateral electric auras, battery-conscious idle breathing)
  - 7-screen First-Launch `OnboardingWizardScreen` (Welcome + Local Mode, Google Sign-In, Permissions without Camera, AI Provider Setup with live HTTP key validation, Voice Selection with TTS preview, Wake Word Setup `"Hey Touch"`, Ready Online/Offline summary)
  - Upgraded `HomeDashboardScreen` (top status/mic/account bar, 6-state Orb, working Torch/Battery/Time/Calculator/Pause-Stop/Custom shortcut chips, Activity Preview, keyboard-aware `imePadding()` prompt bar with Stop button)
  - 4-Tab Bottom Navigation & Navigation Rail (`Home`, `Saved Books`, `Automations`, `Settings`; `History` removed from bottom bar and preserved as secondary archive)
  - Initial `SavedBooksScreen` + Room v2 (`SavedBookEntity` & `MIGRATION_1_2`)
  - 12-group `SettingsHubScreen` + `NotificationsSettingsScreen` + `AppearanceSettingsScreen` + enhanced `PermissionCenterScreen` (`Background Assistant Operation`)
  - 5-language localization (`en`, `bn`, `hi`, `ar` RTL, `es`) & `android:enableOnBackInvokedCallback="true"`
