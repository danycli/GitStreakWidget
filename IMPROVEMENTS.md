# GitStreakWidget — Unpolished & Unimplemented Features Audit

Audited on 2026-11-17 against `master` @ `126a272`. Every item below was found by reading the
source, not by guessing. Items marked **Fixed** were addressed in the same change; the rest are
documented so they can be prioritised later.

> **Status in v1.2:** fixed since this audit: 1.4, 2.2, 2.3, 2.4, 2.5 (the three daily slots are gone,
> the widget checks about every 15 minutes), 3.1, 3.3, 3.4 (the strip now has 7 days and marks today),
> 3.5, 4.2, 4.3, 4.4, 4.5, 4.6, 5.1 (debug builds install as a separate app) and 5.3.
> Still open: 5.2 (no CI). The text below describes the state before v1.2.

---

## 1. Security & credential handling

### 1.1 Encrypted preferences were included in Android backups — **Fixed**
`backup_rules.xml` and `data_extraction_rules.xml` were the untouched project-template stubs, so
Auto Backup uploaded `GitStreakPrefs.xml` to Google Drive. That file is encrypted with a key that
lives in the device Keystore and is **never** backed up, so after a restore every read threw and the
app/widget could not show anything. Both rule files now exclude `GitStreakPrefs.xml` from
cloud backup and from device-to-device transfer.

### 1.2 No recovery if the encrypted store becomes unreadable — **Fixed**
`PreferencesHelper.getEncryptedSharedPreferences` had no failure handling. Any `AEADBadTagException`
(after a restore, a Keystore reset, or a factory-reset restore) propagated out of the widget provider
and the worker. It now falls back to deleting the corrupt store and recreating it, so the user gets a
clean "setup required" state instead of a crash.

### 1.3 PAT was displayed in clear text — **Fixed**
The personal access token was typed and rendered as plain text in both the Compose login form and the
widget configuration dialog, and could be picked up by the keyboard's learning/autofill. Both fields
now use a password transformation / `textPassword` input type with autofill disabled.

### 1.4 Removing the last widget wipes saved credentials (by design, documented)
`GitWidget.onDisabled` clears the encrypted store. Removing and re-adding the widget therefore forces
the user to paste the PAT again, and the main app falls back to the login screen. This matches the
README ("automatically wipe credentials"), but it is surprising in practice.

*Suggested fix:* keep credentials, only cancel scheduled work, and offer an explicit "Disconnect"
action in the app instead.

### 1.5 No in-app way to disconnect
There is no logout/reset button. The only ways to clear credentials are uninstalling the app, clearing
storage in system settings, or removing every widget. *Unimplemented.*

---

## 2. Data freshness & background sync

### 2.1 App refresh did not tell the widget or the scheduler — **Fixed**
`GuideScreen` fetched fresh data on open but only wrote `cached_streak_data`. The home-screen widget
kept its old numbers until the next background slot, and `streak_counted_date` was never set, so the
next 08:00/14:00/20:00 check re-hit the API for a streak that was already counted. The app now writes
the counted date and refreshes the widget immediately.

### 2.2 No "last updated" information anywhere
Neither the widget nor the app says how old the displayed streak is, so a stale widget is
indistinguishable from a fresh one. *Unimplemented* — needs a `last_updated` timestamp pref plus a
relative-time label in `git_widget.xml` and the dashboard. Recommended next.

### 2.3 Widget shows cached data silently when the token is rejected
A 401 from GitHub makes the worker log and retry, but the widget keeps showing the old streak with no
indication that the token is invalid. *Unimplemented* — persist the last error and surface a "Token
expired — tap to fix" state.

### 2.4 Retry + re-arm can double up work
On a retryable error the worker calls `scheduleStreakChecks(...)` and also returns `Result.retry()`.
Unique work names keep this from duplicating in practice, but the intended behaviour is unclear and
the retry adds an extra network call a few seconds later for a failure that is usually persistent
(no connectivity). *Minor.*

### 2.5 Check slots are not exact
`OneTimeWorkRequest` with an initial delay is inexact: Doze and app-standby can delay an 08:00 check
by minutes to hours, and a device that is off at a slot fires it on next boot. If near-exact timing
matters, `AlarmManager.setExactAndAllowWhileIdle` (with `SCHEDULE_EXACT_ALARM` on API 31+) would be
needed. Deliberately not changed: the current design is battery-friendly and self-healing.

### 2.6 `updatePeriodMillis="1800000"` re-renders the widget every 30 minutes
Harmless (it only re-renders cached data, no network), but it is redundant with the three scheduled
checks and wakes the launcher 48 times a day. Could be raised to a few hours or dropped.

---

## 3. Widget behaviour

### 3.1 No resize handling
`onAppWidgetOptionsChanged` is not overridden, so rotating/resizing the widget does not re-render it
and the layout can look wrong until the next broadcast.

### 3.2 No per-widget cleanup
`onDeleted` is not implemented; nothing per-widget is stored today, so nothing leaks, but any future
per-widget state would need it.

### 3.3 "Setup App" state is cramped
The setup state reuses the 36sp streak counter for the words "Setup App", which overflows a 3×2
widget in some launchers. A dedicated layout/`setTextViewTextSize` would be safer.

### 3.4 Week strip is a rolling six days, not a calendar week
`day_0..day_5` map to today, yesterday, … five days back, so the row starts on a different weekday
every day and the labels jump around. Either fix the labels or render a fixed Mon–Sun week.

### 3.5 Manual refresh has no visible failure state
Tapping the refresh icon sets "Syncing..." and relies on the worker broadcast. If the fetch fails,
the status reverts to whatever cached text existed with no error hint.

---

## 4. App (Compose) polish

### 4.1 Light system theme on a permanently dark UI — **Fixed**
`Theme.GitStreakWidget` inherited `android:Theme.Material.Light.NoActionBar`, so the window background
flashed white before Compose drew and system bar icons were styled for a light app. It now inherits
the dark Material theme; the widget configuration activity uses the same theme instead of
`Theme.DeviceDefault` (which could be light while the layout is dark).

### 4.2 Hardcoded, non-translatable UI strings
`strings.xml` contains four entries, while the login screen, dashboard and widget configuration have
all copy inlined in Kotlin/XML ("Launch Tracker 🔥", "Ready to fire up your streak!", "System:
Operational", …). Nothing is translatable and some strings are markdown-flavoured emoji. *Unimplemented.*

### 4.3 Dead resources
`widget_day_item.xml` is unused (the widget builds its six day boxes inline), `strings.xml` has
`appwidget_text`/`add_widget` leftovers, and `colors.xml` still holds the template's purple/teal
palette while the real colours are hardcoded hex values in Compose and XML. Cleanup only.

### 4.4 Dashboard always claims "System: Operational"
The green check row is static — it does not depend on whether the last sync succeeded, so it lies
when the token is invalid or the device is offline.

### 4.5 No streak history visualisation in the app
The README advertises "abstract contribution grids", but the dashboard shows only the number. The
hero grid on the login screen is a fixed decorative pattern, not real data.

### 4.6 Compose UI has no accessibility semantics
Meaningful images (GitHub mark, fire mascot, refresh icon) mix `contentDescription = null` with
missing labels; the refresh and avatar states are conveyed by colour only.

---

## 5. Build, test & release

### 5.1 Instrumented tests cannot run against the installed app — **Known limitation**
`MainAppTest`/`ExampleInstrumentedTest` need `connectedDebugAndroidTest`, which installs the debug
APK. The phone currently has a **release-signed** build whose key differs from the local debug key,
so installing debug over it fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Running them requires
uninstalling the app (losing saved credentials) or pointing the debug build at the release keystore.

### 5.2 No CI
Nothing runs the unit tests or builds the APK on push. A minimal GitHub Actions workflow
(`./gradlew testDebugUnitTest assembleDebug`) would catch regressions like the plain-vs-encrypted
SharedPreferences bug that broke background sync.

### 5.3 Version is pinned at `versionCode = 1` / `versionName = "1.0"`
Releases must bump it by hand; the README badge and the release APK name already disagree with the
manifest over time.

### 5.4 Unused dependencies and leftovers
`robolectric`, `mockwebserver`, `kotlinx-coroutines-test` are declared for tests but only the first
two are used; `ExampleUnitTest` (`2 + 2`) is still the template stub; `app_widget_background`
drawables/styles come from the widget template and are unused by `git_widget.xml`.

---

## Priority for the next pass

1. Last-updated timestamp in widget and dashboard (§2.2).
2. Surface auth/offline failures instead of silently showing stale data (§2.3, §4.4).
3. Explicit "Disconnect" instead of wiping credentials on widget removal (§1.4, §1.5).
4. Move UI copy into `strings.xml` (§4.2).
5. CI workflow for unit tests + debug build (§5.2).

---

## Changes made in this pass

| Area | Change |
|---|---|
| `PreferencesHelper` | Cached singleton + recover from an unreadable/corrupt encrypted store |
| Backup rules | Exclude `GitStreakPrefs.xml` from cloud backup and device transfer |
| `MainActivity` | PAT field masked; a successful dashboard fetch now writes `streak_counted_date`, caches data and refreshes the widget |
| `activity_config.xml` | PAT field masked, autofill disabled |
| `themes.xml` / manifest | Dark app theme; config activity uses it instead of `Theme.DeviceDefault` |
| `GitWidget` | Six-day strip extracted into testable `recentDays()` |
| Tests | `PreferencesHelperTest`, `WidgetDaysTest` added |
