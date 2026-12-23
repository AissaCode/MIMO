# MIMO

A gentle Android digital-wellbeing companion. MIMO helps you see your **real**
screen time for today, set a friendly daily limit, and get a calm nudge when
you approach or pass that limit — with honest empty states instead of invented
numbers, and no guilt-tripping.

> **Status:** MVP `0.2.0-mvp-alerts` (versionCode 2) — the first testable slice
> of a larger planned product. See [PHASE_REPORT.md](PHASE_REPORT.md) for what
> is implemented, what was tested in the build environment, and what is
> intentionally still ahead. The debug build is **not** a signed release and
> has **not** yet been device-verified.

![Android](https://img.shields.io/badge/Android-26%2B-brightgreen) ![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-blue) ![License](https://img.shields.io/badge/license-MIT-green)

## ⬇️ Download for Android — direct APK

[![Download MIMO APK](https://img.shields.io/badge/Download_MIMO_APK-v0.2.0-brightgreen)](https://github.com/AissaCode/MIMO/releases/download/v0.2.0/MIMO-v0.2.0-mvp-debug.apk)

**[Download MIMO-v0.2.0-mvp-debug.apk](https://github.com/AissaCode/MIMO/releases/download/v0.2.0/MIMO-v0.2.0-mvp-debug.apk)** — tap the link and the APK downloads directly to your Android phone. Then confirm the install when Android asks, and grant **Usage access** from inside the app (the in-app card walks you through Android Settings) to see your real screen time for today.

- Size: 10,637,277 bytes · SHA-256: `c52fc7b27460d986b39baad6225aaf95f0aa18b8d7231621b3bf9dd5d2dd4702`
- This is a **debug APK** for on-device testing — not a signed release and not on Google Play. It has not yet been verified on a physical device.
- Release page: [MIMO v0.2.0](https://github.com/AissaCode/MIMO/releases/tag/v0.2.0)

> **عربي:** اضغط رابط التحميل أعلاه لينزل الـAPK مباشرة على هاتفك، ثم أكّد التثبيت


## What MIMO does today (implemented in this MVP)

- **Real screen time, not estimates from the app:** reads today's foreground
  usage from Android's `UsageStatsManager` — only after you grant *Usage
  access* in Android Settings. MIMO itself is excluded from the totals.
- **Honest states:** without the permission (or with no usage recorded) the app
  explains what is missing and shows an empty state. It never fabricates
  statistics to fill a chart.
- **One editable daily limit** (15–1440 minutes, stored locally with
  DataStore) with remaining/overtime math covered by unit tests.
- **Real limit alerts:** a "close to your limit" alert at 80% and an
  "over your limit" alert when you pass it — checked in-app when today's data
  loads or the limit changes, and in the background with WorkManager (at most
  every 15 minutes). Anti-repeat rule: at most one approach alert and one
  over-limit alert per day; alerts require the notification permission and
  are never sent without Usage access.
- **MIMO, the character:** an original character drawn in code with Compose
  Canvas (not stock art and not any reference image) with five expressions
  tied to your real state (curious / thinking / happy / gently worried near
  or over the limit), light breathing, blinking, and tail sway, plus a short
  Arabic/English message that follows the state.
- **Initial app categorization** from Android's `ApplicationInfo.category`
  when available, with a documented package-name heuristic fallback (designed
  to become manually editable later).
- **English + Arabic UI** with real RTL support (`supportsRtl`, Arabic string
  resources), and a warm light/dark theme that follows the system.
- **Local-first privacy:** `allowBackup=false`, no ads/trackers, no usage
  history uploaded anywhere. Settings, the alert toggle, and the last-alert
  marker stay on the device.

## Screenshots

Rendered directly from the app's real Jetpack Compose UI code (Paparazzi
snapshot renders of the actual `HomeTab` / `LimitsTab` / `SettingsTab`
composables) in honest states — no invented usage numbers. Device screenshots
from a physical phone will replace these after on-device testing.

| Home — Usage access | Home — empty state (access on, no usage yet) |
|---|---|
| ![Home without Usage access](docs/screenshots/home-usage-access.png) | ![Home with access but no usage recorded](docs/screenshots/home-empty-state.png) |

| Limits — daily limit & alerts | Settings — privacy |
|---|---|
| ![Limits tab](docs/screenshots/limits.png) | ![Settings tab](docs/screenshots/settings.png) |

## Usage access (required for real numbers)

Android keeps per-app usage statistics behind a special permission that the
app cannot grant itself:

1. Open MIMO and read the explanation card.
2. Tap **Open Usage access settings** (or go to Android Settings → Apps →
   Special app access → Usage access).
3. Select **MIMO** and allow *Permit usage access*.
4. Return to MIMO and tap **Check again**.

Until then, totals stay empty on purpose — that is the honest behaviour, not
a bug.

## Build from source

Requirements: JDK 17, Android SDK 34, Gradle 8.9 (wrapper included).

```bash
git clone https://github.com/AissaCode/MIMO.git
cd MIMO
./gradlew testDebugUnitTest   # 12 unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

`assembleDebug` produces an unsigned **debug** APK for testing on your own
device. There is no signed release build in this repository; release signing
would use the maintainer's own keystore and is not claimed anywhere here.

## Architecture (current MVP)

- Native Android: Kotlin + Jetpack Compose + Material 3, lightweight MVVM.
- `domain/` — pure logic: daily-limit math, limit-alert policy, app
  categorization heuristic, duration formatting.
- `data/` — `UsageRepository` (UsageStats/AppOps), `SettingsRepository`
  (DataStore), `LimitNotifier`, `LimitCheckWorker` (WorkManager).
- `ui/` — `MimoApp` with three tabs (Home · Limits · Settings),
  `ui/character/` (Canvas-drawn MIMO), `ui/theme/` (warm light/dark colors).

## Known limitations (stated plainly)

- UsageStats figures are Android's own estimates; they vary by OEM, multi-window
  use, and when the system flushes statistics.
- Sessions and screen-unlock counts need `UsageEvents` and are **not**
  implemented in this MVP.
- WorkManager periodic checks run at most every 15 minutes and may be delayed
  by battery saver / Doze / OEM restrictions, so an alert may arrive after the
  exact moment you cross the limit. Alerts also need the notification
  permission and are never shown if Android blocks them.
- The MVP character is a simple 2D Canvas drawing used to validate expressions
  and state messages — not the final animated character assets.
- Not yet device-verified end-to-end (install, Usage access numbers vs Android
  Settings, alert delivery on a physical phone). Device acceptance testing is
  the next milestone before the MVP is called complete.

## Roadmap (planned, not yet implemented)

The full MIMO vision is preserved in phases — nothing below is claimed as done:

1. **Phase 2:** animated over-limit experience / floating companion where
   Android permits (with a rich-notification fallback), per-app and per-category
   limits, manual category editing, break/bedtime schedules.
2. **Phase 3:** interactive daily/weekly/monthly/yearly analytics from real data.
3. **Phase 4:** MIMO's living world, environments, progression/XP, outfits and
   decorations.
4. **Phase 5:** Time Reclaimed, personal activity timers, Smart Habit Coach,
   personal-growth dashboard (potential time kept separate from logged time).
5. **Phase 6:** daily missions, weekly challenges, achievements and rewards.
6. **Phase 7:** full Spanish and Simplified Chinese, bundled fonts, manual
   themes, Room with full export/delete, published privacy policy, complete
   device testing, and any signed release with the maintainer's own key.

Full phase details: [PHASE_REPORT.md](PHASE_REPORT.md).

## Privacy

MIMO is local-first: usage statistics are read on-device from Android's
UsageStats service and are not sent to any server by this app. MIMO stores only
your daily limit, the alerts toggle, and the last-alert marker locally. There
are no advertising IDs, trackers, or analytics SDKs in this MVP.

## عربي — ملخص سريع

MIMO رفيق عافية رقمية لأندرويد يقرأ **وقت استخدامك الحقيقي اليوم** من
`UsageStatsManager` بعد منح صلاحية Usage Access، ويضع حدًا يوميًا قابلًا
للتعديل مع تنبيهات فعلية عند 80٪ من الحد وعند تجاوزه، وشخصية لطيفة مرسومة
بالكود تتفاعل مع حالتك. عند غياب الإذن أو البيانات تظهر حالة فارغة صادقة دون
أرقام مختلقة. هذه نسخة MVP (0.2.0) قابلة للبناء والاختبار؛ التحقق على جهاز
حقيقي والتوقيع النهائي ما زالا خطوات لاحقة موثقة في `PHASE_REPORT.md`.

## License

[MIT](LICENSE)
