# DayNote Daily

Personal Android diary for Usman. Package `com.daynotedaily.app`, version 2.1.0 (6).
Supports Android 8.0 (API 26) and later. This project continues the DayNote Daily
starter from usman27711/DayNoteDaily at 40cedc8, using its original SQLite tables,
Compose screens and the application files in the starter archive.

## Pro features

All features are available offline. This personal edition has no ads, billing or account.
Install a correctly signed update over the original DayNote Daily personal release to keep its records.
Before updating, use Settings → Export backup in 1.0 as a precaution and keep the old ZIP private.
SQLite schema version 4 adds task category, priority and details to version 3. Existing records are preserved.

- **Settings → Set PIN** asks for a new six-digit DayNote PIN twice. Store it safely. There is no forgotten-PIN reset. The app locks on leaving it, including visits to the system file picker. Enable **Fingerprint / biometrics** separately on Android 9+ devices that have enrolled biometrics. Any method Android accepts through its biometric prompt may be used. Keep your PIN for fallback. You can turn the lock off by entering the PIN.
- **Settings → Colour theme** offers Forest, Ocean, Plum and Sunset.
- **History → Monthly** or **Yearly** shows the spending chart under the report. It compares expenses to the previous period, includes average expense and savings rate, and counts the longest streak of consecutive journal days within the period. Task completion uses deadlines. If no income was recorded, the savings rate is omitted.
- **Save PDF report** exports the selected period. PDFs include financial details and activity counts. Long transaction labels may be shortened to fit. These reports are unencrypted and exclude journal text, task titles and photos.
- **Settings → Create backup** asks for a file location first, then a password. Wait for the success message. Cancelling may leave an empty file. Keep the password private. Recovery requires this password even if you remember the app PIN. Use **Restore encrypted backup** to restore the .dnb file, including photo copies. **Restore an older ZIP backup** accepts original 1.0 backups. Restoring a v2.0 backup replaces all current records. Older backups replace journal, tasks and transactions but leave the new Life Manager records intact. Back up first. Your theme, daily reminder preference and PIN remain local to the device.

## Weekly Upgrade #01 — Smart Monthly Life Report

Open Today → Smart Monthly Life Report, or History → Monthly. Use the existing month arrows.
The report shows PKR income, spending, balance and expense categories, comparison with
the previous month, journal days and longest streak, mood distribution, photo count,
and tasks completed/remaining by **due date**. Journal consistency uses elapsed days,
not future days. All figures are derived from the existing records offline. No database
schema changes, network permission, AI API or new storage are introduced. Yearly history,
calendar browsing, existing insights and PDF export remain available.

GitHub Actions builds a separate-install debug preview (`com.daynotedaily.app.preview`)
and an unsigned release with the original package `com.daynotedaily.app`. The latter
must be signed privately with the original release key before updating the Pro APK.
Do not uninstall the existing app. Export an encrypted backup before attempting an
in-place update. The preview is not an in-place update and starts with separate storage.

## Life Manager 2.0 — categorized tools

From Today, tap All categories or the grid icon at the top. Journal & memories,
Productivity, Money, Wellbeing, and Insights & security group the existing and new modules.

- Habit tracker: daily check-ins, past-date check-ins, current streaks.
- Goals: numerical targets, progress and quick +1 / -1 controls.
- Quick notes: title, category, searchable notes.
- Checklists: categorized, searchable, tickable items.
- Monthly budgets: all-expense or category-specific limits, using actual PKR expenses for the chosen month.
- Wellness: personal water, sleep-minute and energy logs, one record per date. Not medical advice.

The new records are included in encrypted backups and remain offline. The Smart Monthly
Life Report continues to summarize journal, task and money records as before.

## 2.1.0 — Managed Life

Task planner now groups overdue, today, upcoming and completed tasks, with categories,
priority, searchable details, and due dates. Money shows category totals and filterable
transactions grouped by date. Life Manager includes record counts, search, status and
category filters, sorting, per-category grouping and a seven-day habit view.
History searches journal text/moods, marks days with Life Manager records, and includes
monthly habit, wellness, note and budget activity in the report and PDF. Goals and checklists
are current snapshots, not historic completion events. Settings shows counts of saved data.
Backups preserve the new task metadata; older backups default it to General/Normal/empty.

## Phone guide

- **Today** opens your current day. Tap **Write entry** to add a mood, six reflections and photos. Tap **Save entry** at the bottom. Save before leaving the app. The editor does not automatically save drafts.
- **Tasks** lets you add a due date and an optional reminder. Use the checkbox to mark a task done or reopen it. Tap the pencil to change or delete it.
- **Money** shows monthly totals in PKR. Tap **Add record**, choose **Expense** or **Income** and set the date. Tap any record to edit it or delete it. Use the arrows to change months.
- **History** shows a dot for each day with saved records. Select a date, or use **Jump to date**. Scroll below the day to see the monthly report. Tap **Yearly** for the annual summary and a list of months. Task counts use due dates.
- The gear opens **Settings**. The daily reminder defaults to 8 PM local time. Android 13 and later require notification permission. Tap a journal notification to open today's entry. Task notifications open the task list. Reminders use inexact alarms and may arrive late, particularly during battery saving. Open the app again after force-stopping it.

## Data and privacy

App storage is private to the Android app. App lock restricts access through the interface. It does not encrypt the local SQLite database or local photos. There is no account, network permission or analytics service. Protect your device with a screen lock. The app requests access to photos you choose and saves reduced JPEG copies, so keep originals for full quality. Android automatic app backup is disabled in the manifest. Version 1.0 ZIP files are unencrypted. Version 1.1 .dnb archives use PBKDF2-HMAC-SHA256 and AES-256-GCM with authenticated chunks and an end marker. Allow free space for the temporary app-private ZIP while creating or restoring a backup. Storage providers chosen in the system file picker may sync your files. Choose device storage to keep them offline.

## Build and signing

Use JDK 17, Android SDK 35, Build Tools 34.0.0 and the included Gradle 8.9 wrapper.
Run `bash ./gradlew :app:testDebugUnitTest :app:assembleDebug` for a test APK.
For release, run `bash ./gradlew :app:testReleaseUnitTest :app:assembleRelease`.
The release output is `app/build/outputs/apk/release/app-release-unsigned.apk`.
Sign it with Android Build Tools apksigner and the same private key for subsequent updates.
Increment versionCode before publishing an update. The signing key is excluded from the source.

The public GitHub Actions workflow runs unit tests and builds debug and unsigned release artifacts on pushes to main, feature/monthly-report or feature/life-manager and manual runs.
A new runner can create a different debug signature. A debug build cannot replace the separately signed personal release. Do not uninstall a used copy without an exported backup.

## Project repair

The uploaded module script was a copy of the root script with all plugins set to apply false.
The original checkout produced “Task 'assembleDebug' not found in root project 'DayNoteDaily' and its subprojects.”
The corrected module applies the Android, Kotlin and Compose plugins, sets both JVM targets to 17
and supplies the manifest and theme. The workflow calls a version-pinned wrapper and requires an APK artifact.
The SQLite schema migrates the original tables to version 2, adding an alarm field and integer paisa.
The old starter's temporary gallery links may no longer have access. Reattach such pictures before export.
