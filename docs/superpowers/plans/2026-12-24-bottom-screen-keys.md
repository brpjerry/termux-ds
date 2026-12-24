# Bottom-screen Extra Keys Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Termux's extra keys live on a dual-screen handheld's bottom screen, in a fork that is easy to keep in step with upstream.

**Architecture:** A new package `com.termux.app.ds` owns a non-focusable `Presentation` on the second built-in display that hosts the existing `ExtraKeysView`. `TermuxActivity` only gets one-line hooks. herdr shortcuts are macros in the default `extra-keys` value.

**Tech Stack:** Java 8 source level, Android Gradle Plugin 8.13, JUnit 4, Robolectric 4.10, GitHub Actions.

**Spec:** `docs/superpowers/specs/2026-12-24-bottom-screen-keys-design.md`

**Execution:** native, one session; each task is one PR into `ds`, taken through pr-review-loop.

## Global Constraints

- `master` is never committed to; it only fast-forwards to upstream.
- Upstream files change as little as possible; upstream workflow files are not edited.
- `minSdkVersion` 21, application id `com.termux`, both unchanged.
- Commit subjects follow upstream: `Added: `, `Changed: `, `Fixed: `.
- Every new test is preceded by `// Bugs caught: 0, False positives: 0`.
- The keystore, its password and device addresses never enter the repo.

## Review Focus

1. A TV or USB-C monitor is connected: the keys stay where they were (Task 2, `externalDisplayIsNotUsed`).
2. Termux itself is moved to the bottom screen: normal key bar, no keys window over the terminal (Task 2, `activityOnSecondScreenIsNotUsed`).
3. The bottom panel is switched off while Termux is open: the key bar returns to the top (Task 2, `panelThatIsOffIsNotUsed`, plus device check).
4. A device that doesn't say what kind of display it has: normal key bar (Task 2, `unknownDisplayTypeIsNotUsed`).
5. The user already has `extra-keys` in `termux.properties`: it fully replaces the new default (Task 3, existing property path, device check).

---

### Task 1: Fork setup

**Files:**
- Modify: `app/build.gradle` (`versionCode`, `signingConfigs`, `buildTypes.release`)
- Create: `.github/workflows/ds-ci.yml`, `.github/workflows/ds-release.yml`, `docs/fork.md`
- Add: the spec and this plan

**Interfaces produced:**
- Env `TERMUX_DS_VERSION_CODE` (integer; default is upstream's value).
- Env `RELEASE_KEYSTORE`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`; without `RELEASE_KEYSTORE`, release builds stay unsigned as upstream.
- Tag `v<upstream version>-ds.<n>` publishes `termux-ds-<version>-arm64-v8a.apk` with `versionCode` 2000 + n.

- [ ] Create `ds` from `master`, push it and make it the default branch.
- [ ] Generate `~/.android/release/termux-ds-release.jks` (PKCS12, RSA 4096, alias `termux-ds`, 30 years) and a password file, both mode 600. Store as repo secrets `RELEASE_KEYSTORE_BASE64` and `RELEASE_KEYSTORE_PASSWORD`.
- [ ] Edit `app/build.gradle`. Check: `assembleRelease` with the env set gives an APK whose `apksigner verify --print-certs` digest is the key's and whose `aapt2 dump badging` shows the given version; with no env, `assembleDebug` still works.
- [ ] Write `ds-ci.yml`: push to `ds`, PRs, and `workflow_call`; JDK 17; `./gradlew test :app:assembleDebug`; keep the arm64 debug APK.
- [ ] Write `ds-release.yml`, modelled on stickboard-ds: tag `v*-ds.*`, runs CI, checks that the tag's version starts with `versionName`, builds, verifies the certificate digest, publishes with `SHA256SUMS`.
- [ ] Write `docs/fork.md`: branches, sync steps, release steps, key fingerprint, install note.
- [ ] Open the PR into `ds`, run the review loop, merge. Disable upstream's workflows in Actions settings.

### Task 2: Keys on the bottom screen

**Files:**
- Create: `app/src/main/java/com/termux/app/ds/SecondScreen.java`, `app/src/main/java/com/termux/app/ds/SecondScreenKeys.java`
- Modify: `app/src/main/java/com/termux/app/TermuxActivity.java`
- Test: `app/src/test/java/com/termux/app/ds/SecondScreenTest.java`

**Interfaces produced:**
- `SecondScreen.isUsable(int displayId, int activityDisplayId) -> boolean`
- `SecondScreen.isBuiltIn(int connectionToSinkType, String description) -> boolean`
- `SecondScreen.find(Activity activity) -> @Nullable Display`
- `SecondScreen.keysHeightPx(float rowHeightPx, float fromDensity, float toDensity, int rows, float scale) -> int`
- `SecondScreenKeys(TermuxActivity)` with `onStart()`, `onStop()`, `update()`

- [ ] Write the failing tests. On Android 16 an app's `Display.toString()` leaves out the display's type (the shell's doesn't), so the connection in `DeviceProductInfo` (Android 12 and later) decides, and the text only counts when the connection is unknown:
  - `panelIsBuiltInWhenItsConnectionSaysSo`: `CONNECTION_TO_SINK_BUILT_IN`, no type in the text → true
  - `panelIsBuiltInByTypeWhenItsConnectionIsUnknown`: `type INTERNAL`, and `type BUILT_IN` (before Android 11) → true
  - `externalDisplayIsNotBuiltIn`: direct or transitive connection, or `type EXTERNAL`, `HDMI`, `WIFI`, `OVERLAY`, `VIRTUAL` → false
  - `displayThatDoesNotSayWhatItIsIsNotBuiltIn`: unknown connection, no type → false
  - `onlyAnotherScreenIsUsed`: display 2 with the activity on 0 → true; display 0 → false
  - `activityOnSecondScreenKeepsItsKeys`: display 2 or 0 with the activity on 2 → false
  - `keysHeightFollowsTheSecondScreensDensity`: (75, 2, 2, 2 rows, 1) → 150; (86.25, 2.3, 2, 3 rows, 1) → 225; scale 2 doubles it
- [ ] Run `./gradlew :app:testDebugUnitTest --tests '*SecondScreenTest'`; expect a compile failure.
- [ ] Implement `SecondScreen`. The activity must be on `Display.DEFAULT_DISPLAY`; candidates come from `DisplayManager.DISPLAY_CATEGORY_PRESENTATION`.
- [ ] Run the tests; expect them to pass.
- [ ] Implement `SecondScreenKeys`. `update()` is idempotent, because display-changed events are frequent:
  - usable screen and `shouldShowTerminalToolbar()`: show the window (`FLAG_NOT_FOCUSABLE`, black, keys at the top under a 24dp gap), hide the pager, `activity.setExtraKeysView(<bottom view>)` so CTRL/ALT are read from it;
  - the second screen is off: dismiss, and restore the pager only after 1 s, because the screen also goes off and on around the main one when the device sleeps and wakes;
  - otherwise: dismiss, restore the pager's visibility from the preference and its own `ExtraKeysView`;
  - `WindowManager.InvalidDisplayException` counts as no usable screen.
- [ ] Hook into `TermuxActivity`: create after `setTerminalToolbarView`; `onStart`/`onStop`; `update()` from `toggleTerminalToolbar`, `reloadActivityStyling` and `onConfigurationChanged`.
- [ ] Open the PR as in Task 1. Before merging, uninstall F-Droid's Termux from the Duo, install a build signed with the release key, and check there: keys appear and type; focus stays on top; CTRL then a StickBoard letter; swipe-up on `-`; long-press repeat and lock; Home, return, screen off and on; Termux moved to the bottom screen; key bar toggle.

### Task 3: herdr keys

**Files:**
- Modify: `termux-shared/src/main/java/com/termux/shared/termux/settings/properties/TermuxPropertyConstants.java` (`DEFAULT_IVALUE_EXTRA_KEYS`)
- Modify: `docs/fork.md`
- Test: `app/src/test/java/com/termux/app/ds/DefaultExtraKeysTest.java`

- [ ] Write the failing tests (Robolectric, for `org.json`), parsing the default through `ExtraKeysInfo`:
  - `defaultKeysAreThreeFullRows`: 3 rows of 7
  - `upstreamRowsAreUnchanged`: rows 1 and 2 have upstream's keys
  - `herdrRowSendsHerdrsDefaultShortcuts`: tap macros `CTRL b`, `CTRL b c`, `CTRL b p`, `CTRL b n`, `CTRL b g`, `CTRL b v`, `CTRL b z`; swipe-up macros `CTRL b ?`, `CTRL b X`, `CTRL b [`, `CTRL b TAB`, `CTRL b w`, `CTRL b -`, `CTRL b q`
- [ ] Run them; expect failures on the row count.
- [ ] Add the row, with labels `^B`, `new`, `◀tab`, `tab▶`, `goto`, `split`, `zoom` and the swipe-up labels from the spec.
- [ ] Run them; expect them to pass.
- [ ] Open the PR as in Task 1. On the Duo, check each key against a real herdr session and that StickBoard still leaves all three rows visible.

### Release

- [ ] Tag `v0.118.0-ds.1` on `ds`, watch the release, check the published APK's certificate and version, and install it over the test build.
