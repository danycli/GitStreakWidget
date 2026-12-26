<div align="center">

<a href="https://github.com/danycli/GitStreakWidget/releases/latest"><img src="docs/images/banner.svg" width="100%" alt="GitStreak: your GitHub streak, on your home screen"></a>

<br>

[![Latest release](https://img.shields.io/github/v/release/danycli/GitStreakWidget?style=for-the-badge&label=Release&labelColor=161B22&color=238636&logo=github&logoColor=white)](https://github.com/danycli/GitStreakWidget/releases/latest)
![Android 8.0 and up](https://img.shields.io/badge/Android-8.0%2B-39D353?style=for-the-badge&labelColor=161B22&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&labelColor=161B22&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?style=for-the-badge&labelColor=161B22&logo=jetpackcompose&logoColor=white)

### Did I commit today? Look at your home screen.

GitStreak is a free Android app and widget that shows your GitHub contribution streak, today's contributions and your last 7 days.

**[⬇️ Download the APK](https://github.com/danycli/GitStreakWidget/releases/latest)** &nbsp;·&nbsp; [Features](#-features) &nbsp;·&nbsp; [Get started](#-get-started) &nbsp;·&nbsp; [How it works](#%EF%B8%8F-how-it-works) &nbsp;·&nbsp; [Build it](#%EF%B8%8F-build-it)

</div>

<br>

## 🧩 One widget, every size

Resize it and the layout changes to fit, from a tiny streak counter to your whole week. The flame burns once today counts. Until then it stays dim.

<div align="center">
<img src="docs/images/widgets.png" width="100%" alt="The GitStreak widget in several sizes: a week with 26 contributions today, a day still without a commit, a square, a row, a tiny counter, and one saying that the token expired">
</div>

<br>

## 📱 The app

<div align="center">
<table>
<tr>
<td align="center" width="33%"><img src="docs/images/app-sign-in.png" width="250" alt="Sign-in screen with a GitHub username and an optional access token"></td>
<td align="center" width="33%"><img src="docs/images/app-dashboard.png" width="250" alt="Dashboard with a 315 day streak and 26 contributions today"></td>
<td align="center" width="33%"><img src="docs/images/app-pending.png" width="250" alt="Dashboard while offline, with a dim flame and 11 hours 25 minutes left today"></td>
</tr>
<tr>
<td align="center"><b>Just a username</b><br><sub>No password. A token is optional.</sub></td>
<td align="center"><b>Streak safe</b><br><sub>A year of contributions at a glance.</sub></td>
<td align="center"><b>Clock ticking</b><br><sub>See the time left, even offline.</sub></td>
</tr>
</table>
</div>

<br>

## ✨ Features

| | |
|---|---|
| 🔄 **Fresh by itself** | Checks GitHub about every 15 minutes until today counts, then about once an hour, and whenever you open the app. |
| 👆 **Refresh in one tap** | Just pushed? Tap refresh on the widget. |
| 📊 **Your year in green** | Contribution graph, longest streak, total contributions and active days. Tap a day to see its count. |
| ⏳ **Time left today** | Shows how long you have to save your streak. |
| 📡 **Honest when offline** | Tells you when it is offline or your token has expired, and when it last updated. |
| 🔒 **Encrypted on your phone** | Your username and token are stored encrypted, and removed when you sign out. |
| 🪶 **About 2 MB** | Small download, no ads. |

<br>

## 🚀 Get started

1. **Download** `GitStreak_v1.2.apk` from the [latest release](https://github.com/danycli/GitStreakWidget/releases/latest).
2. **Open it** on your phone, and allow installs from your browser or file manager if Android asks.
3. **Enter your GitHub username** and tap **Start tracking**.
4. **Tap "Add to home screen"**, or long-press your home screen and pick GitStreak from the widgets.

> [!NOTE]
> GitStreak is not on the Play Store, so Play Protect may warn you about an unknown app. Only install the APK from this repository's Releases page.

<details>
<summary><b>🔑 Do I need a token?</b></summary>
<br>

Only to count private contributions that your public profile does not show. Tap **Create a token** in the app, or make a classic [personal access token](https://github.com/settings/tokens) with just the `read:user` scope.

</details>

<details>
<summary><b>🐢 My new commit isn't showing yet</b></summary>
<br>

Tap refresh on the widget. Android decides when background work runs, and battery saving can delay it past 15 minutes. If it still doesn't show, check that the commit [counts as a contribution](https://docs.github.com/en/account-and-profile/reference/profile-contributions-reference) on GitHub.

</details>

<details>
<summary><b>📦 Android refuses to install the update</b></summary>
<br>

Uninstall the old version, install the new one and sign in again. Your streak comes from GitHub, so you won't lose it.

</details>

<br>

## ⚙️ How it works

The app, the widget and the background job all share one refresh path, so they always show the same numbers.

<img src="docs/images/how-it-works.svg" width="100%" alt="The background job, refresh button, app and phone unlock all go through StreakSync, which asks GitHub and saves the result for the widget and the dashboard">

**Your data:** the app talks to GitHub directly. Without a token, if github.com doesn't answer, it sends your username to the public [github-contributions-api](https://github.com/grubersjoe/github-contributions-api) instead. Your token is only ever sent to GitHub.

<details>
<summary><b>🗂️ Project layout</b></summary>

```
app/src/main/java/com/danycli/gitstreakwidget/
├── MainActivity.kt          # Hosts the Compose screens
├── WidgetConfigActivity.kt  # Opened by the launcher when a widget is added
├── GitWidget.kt             # The widget and its layouts
├── GitStreakWorker.kt       # Background jobs
├── StreakSync.kt            # The one refresh path
├── StreakStore.kt           # Account and latest data, encrypted
├── StreakRepository.kt      # GitHub GraphQL, public profile, fallback API
├── StreakData.kt            # Streak calculation
└── ui/                      # Dashboard, sign-in, contribution graph
```

</details>

**Built with** Kotlin, Jetpack Compose, Material 3, RemoteViews, WorkManager, Coroutines, OkHttp and EncryptedSharedPreferences.

<br>

## 🛠️ Build it

Open the project in Android Studio, or use the command line:

```bash
git clone https://github.com/danycli/GitStreakWidget.git
cd GitStreakWidget
./gradlew installDebug        # install on a connected phone, next to the released app
./gradlew testDebugUnitTest   # run the unit tests
```

## 🤝 Join in

- 🌱 **Write code:** start with a [good first issue](https://github.com/danycli/GitStreakWidget/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22) and read the [contributing guide](CONTRIBUTING.md).
- 🐛 **Report a bug or share an idea:** [open an issue](https://github.com/danycli/GitStreakWidget/issues/new/choose).
- 📸 **Show your streak:** post your home screen in [Discussions](https://github.com/danycli/GitStreakWidget/discussions).

<br>

<div align="center">

### 🔥 Keep it burning

If GitStreak keeps your streak alive, give it a ⭐ and tell a friend who codes.

[![Stars](https://img.shields.io/github/stars/danycli/GitStreakWidget?style=for-the-badge&label=Stars&labelColor=161B22&color=39D353&logo=github&logoColor=white)](https://github.com/danycli/GitStreakWidget/stargazers)
[![Share on X](https://img.shields.io/badge/Share-161B22?style=for-the-badge&logo=x&logoColor=white)](https://x.com/intent/post?text=My%20GitHub%20streak%2C%20on%20my%20Android%20home%20screen%20%F0%9F%94%A5&url=https%3A%2F%2Fgithub.com%2Fdanycli%2FGitStreakWidget)
[![Share on Reddit](https://img.shields.io/badge/Share-FF4500?style=for-the-badge&logo=reddit&logoColor=white)](https://www.reddit.com/submit?url=https%3A%2F%2Fgithub.com%2Fdanycli%2FGitStreakWidget&title=GitStreak%3A%20your%20GitHub%20streak%20on%20your%20Android%20home%20screen)

<sub>Made by <a href="https://github.com/danycli">@danycli</a>. Not affiliated with GitHub.</sub>

</div>
