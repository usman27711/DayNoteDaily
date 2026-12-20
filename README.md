# DayNote Daily — Android MVP starter

## Open the project
1. Install Android Studio on your Windows PC.
2. Extract this ZIP.
3. Android Studio → Open → select the `DayNoteDaily` folder.
4. Allow Gradle sync to finish.
5. Connect your Android phone with USB debugging enabled, or use an emulator.
6. Press Run.

## Included in this starter
- Compose dashboard
- Daily journal form with mood and photo picker
- Tasks: add, complete, delete
- Income and expense records
- Local SQLite persistence
- Configurable one-time evening reminder scheduling

## Important MVP limitations
- The reminder is currently scheduled as a one-time notification. For a recurring daily reminder, add a daily rescheduling worker or AlarmManager implementation and request notification permission on Android 13+.
- The reminder UI currently schedules when you save a time, but does not yet persist the chosen time after app restarts.
- Photo picker stores the selected URI string; long-term access/persistent photo backup should be implemented before relying on it.
- No cloud sync, PIN/biometric lock, editing existing entries, calendar browsing, or PDF/CSV export yet.
- This is starter source code, not a signed APK. Build and test it in Android Studio before daily use.

Package: `com.daynotedaily.app`
