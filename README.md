# RECALL — Never Let Learning Fade

A personal, offline, lifetime spaced-revision app for Android.
You add a topic on the day you finish it. RECALL plans every revision after that, sends reminders, and keeps going for as long as you use it.

Native Kotlin · Jetpack Compose · Material 3 (custom design system) · Room · AlarmManager + WorkManager · DataStore.
No internet, no account, no AI API, no subscription.

---

## 1. Get the APK

The APK is built from this project. Pick **one** of these two ways.

### Option A — GitHub builds it for you (no Android Studio, works from a phone browser)

1. Create a free account at github.com and make a **new private repository** (for example `recall`).
2. Upload everything in this folder to it, keeping the folders. On a computer: *Add file → Upload files* and drag the whole folder in. Make sure the hidden `.github` folder is included, along with `gradlew`, `gradle/` and `app/recall-release.jks`.
3. Open the **Actions** tab. The *Build RECALL APK* workflow starts by itself, or you can press *Run workflow*. It takes about 5–8 minutes.
4. Open the finished run, scroll down to **Artifacts**, and download **RECALL-APK**. It's a zip that contains `RECALL-1.0.0.apk`.

The same workflow also runs the scheduling and backup unit tests. If a test fails, the build stops.

### Option B — Android Studio

1. Install Android Studio (Ladybug 2024.2 or newer) and open this folder.
2. Let Gradle sync. It downloads the Android SDK 35 and the libraries.
3. Choose **Build → Build App Bundle(s) / APK(s) → Build APK(s)** with the *release* variant, or from a terminal:
   `./gradlew assembleRelease`
4. The APK is at `app/build/outputs/apk/release/app-release.apk`.

## 2. Install it on your phone

1. Copy the `.apk` to your phone (Google Drive, USB, Telegram "Saved Messages", etc.) and tap it.
2. If Android asks, allow **"Install unknown apps"** for the app you opened it from (Files, Chrome, Drive…).
3. Play Protect may warn that the app is unknown. Choose **More details → Install anyway**. This happens because the app is your own build and isn't from the Play Store.
4. **Updates:** a newer APK built from this project installs straight over the old one and keeps your data. That works because the project includes its own signing key, `app/recall-release.jks`. Never delete or replace that file. A differently-signed APK can't update the app, and you'd have to uninstall, which erases the on-phone data.

## 3. First-time setup (2 minutes, important for reminders)

Open **Settings → Reliability** in RECALL and make all three rows show green:

| Setting | Why |
|---|---|
| Notifications | Android 13+ asks for permission. Without it, nothing can be shown. |
| Exact-time alarms | Lets the daily reminder fire at the exact minute. RECALL requests this automatically on Android 13+. Android 12 may need you to allow it. |
| Battery optimisation → *Don't optimise / Unrestricted* | Stops Android from delaying RECALL in deep sleep. |

**Xiaomi / Redmi / POCO, Realme, Oppo, Vivo, OnePlus, some Samsung:** these phones also kill background apps.
- Turn on **Autostart** for RECALL (Security app → Permissions → Autostart, or App info → Autostart).
- Set battery saver for RECALL to **No restrictions**.
- Optionally lock RECALL in the recent-apps screen.

Then tap **Send a test reminder**.

Even if the OS blocks the exact alarm, RECALL re-checks every few hours (WorkManager) and after every restart, time change or app update. A missed reminder arrives late instead of being lost. Pending revisions never disappear: they stay on Home until you revise, snooze or reschedule them.

## 4. How the schedule works

Day 0 is the day you complete the topic.

| Revision | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 12 | 13 | 14 | 15 | 16 | 17 | 18 | 19 | 20 | 21 |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Day | 1 | 3 | 5 | 8 | 12 | 17 | 24 | 32 | 42 | 55 | 70 | 90 | 120 | 150 | 180 | 210 | 240 | 270 | 300 | 330 | 360 |

After Day 360 the topic moves into **lifetime maintenance**. It starts with a revision every 30 days. Each easy recall adds 10 days, up to a maximum of 60. A partial recall takes off 15 days, down to a minimum of 30. Topics are never retired or deleted automatically.

After you tap **Revised**, RECALL asks how well you remembered. The sheet shows the exact next date for each answer before you choose.

- **Remembered easily**: moves to the next step on the ladder.
- **Partially**: comes back within 3 days and steps back one rung, then climbs again.
- **Forgot**: comes back tomorrow and drops about half-way down the ladder (a shorter sequence). The topic's history is kept.

Other rules:
- Spacing is always counted from the day you actually revise. A late revision doesn't cause a pile-up of back-to-back reviews.
- If you add a topic you finished weeks ago, Revision 1 is due today instead of showing as overdue.
- Snooze and Reschedule move only the next date. They're recorded in the timeline but don't count as revisions.
- Archive pauses reminders and keeps all history. When you restore a topic, it picks up where it left off; if its date has already passed, it becomes due today.

The engine (`domain/RevisionEngine.kt`) is plain, deterministic Kotlin with no randomness and no network. The schedule is a sensible starting model, not a claim that these intervals are perfect for everyone.

## 5. Backing up your data

In **Settings → Backup & restore**:

- **Export full backup (.json)**: every topic and the complete revision history, in a readable, versioned format. Save it to Google Drive or Downloads. **Do this every few weeks, and always before changing phones.**
- **Export topics as spreadsheet (.csv)**: opens in Excel or Google Sheets. It's for viewing only and can't be restored.
- **Restore from backup file**: RECALL first shows what's in the file, then you choose:
  - **Add missing**: keeps everything you have and adds topics that aren't already there. Duplicates are skipped.
  - **Replace all**: makes the app match the backup exactly. Your current data is saved as a safety copy first.
- **Automatic daily backup**: on by default. The last 7 days are kept inside the app, plus safety copies made before every "Replace all". You can restore them from *Restore an automatic backup*.
  ⚠️ These are removed if you uninstall the app, so they don't replace manual exports.
- Android's own Google backup (if enabled on your phone) also includes RECALL's database.

**Moving to a new phone:** export a full backup → install the APK on the new phone → Settings → Restore from backup file → Replace all.

## 6. What was tested, and what wasn't

The build environment used to write this project had no Android SDK, so it couldn't compile the Android parts or run the app on a device. This is what was actually verified:

**Compiled and run (Kotlin 2.0.21, JVM):**
- `RevisionEngineTest`: 13 tests, all passing. They cover Day 0, all 21 ladder dates, lifetime maintenance staying within 30–60 days over 500 cycles, Forgot/Partial logic, late revisions, back-dated topics, snooze, projection, and handling of corrupted state.
- Backup codec: JSON round-trip of every field (including quotes, new lines, Hindi text and nulls), rejection of invalid, foreign, future-version and damaged files, and CSV escaping and formula-injection protection.
- Date formatting.
- A scale simulation: 5,000 topics × 3 years of daily use (≈700,000 revisions). No topic stalled or was lost.

**Not yet verified:** the Compose UI, Room, notifications, alarms, reboot handling and import/export on a real device. These compile for the first time when you build. GitHub Actions also re-runs the unit tests (`RevisionEngineTest`, `BackupCodecTest`).

**Suggested on-device check (10 minutes):**
1. Add a topic dated today. Home should show nothing due, and Calendar should show it tomorrow.
2. Add one with a completion date 10 days ago. It should be due today.
3. Tap Revised → Easily. The sheet should show the next date and a snackbar should confirm it.
4. Set the reminder 2 minutes ahead and lock the phone. The notification should arrive, and tapping it should open the app.
5. Restart the phone. Settings should still show the time, and tomorrow's reminder should still arrive.
6. Export a backup, delete a topic, then restore with *Add missing*. The topic should come back with its history.
7. Change the time zone in system settings. Due dates should stay the same.

If the build or any of these steps fails, send the error text back and it can be fixed.

## 7. Project structure

```
app/src/main/java/com/recall/app/
  domain/RevisionEngine.kt      pure scheduling logic (unit-tested)
  data/                         Room entities + DAOs, repository, DataStore settings
  backup/                       JSON/CSV codec, automatic backup files
  notify/                       notification builder, alarm scheduler, boot/time receivers, WorkManager safety net
  ui/theme/                     design system: colours, type scale, spacing
  ui/components/                topic row, recall sheet, pickers, section headers
  ui/screens/                   Home, My Topics, Topic detail, Add/Edit, Calendar, Progress, Settings
```

**Data safety by design:** dates are stored as local calendar days, so time-zone changes never shift them. Every revision is appended to a permanent log. Destructive database migration is disabled, so a future schema change *must* ship a Room migration (add it to `RecallDatabase.MIGRATIONS`). The schema JSON for each version is exported to `app/schemas/` during builds; commit it.

**Future extension:** cloud backup (e.g. Google Drive) can be added on top of the existing JSON format without changing the core app.

## 8. Notes

- Minimum Android version: 8.0 (API 26). Target: Android 15 (API 35).
- The app uses `USE_EXACT_ALARM` so reminders arrive on time. That's fine for a personal, sideloaded app. If you ever publish to the Play Store, Google limits this permission to alarm and calendar apps.
- The signing key password is stored in `app/build.gradle.kts`. That's acceptable for a private, personal build. Keep the repository private.
