<div align="center">

# GitStreakWidget

**Keep your GitHub contribution momentum visible — right from your home screen.**

![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Release](https://img.shields.io/badge/Release-v1.2-161B22?style=for-the-badge&logo=github&logoColor=white)
---

> A sleek, Android-native widget for developers who want to track daily GitHub contribution streaks —  
> built with a premium **charcoal & green** interface to keep you motivated and consistent.

<!-- Replace with an actual home screen screenshot -->
<img width="270" height="540" alt="image" src="https://github.com/user-attachments/assets/63a5bfd0-104f-4fb4-b71d-3dc8b5071ff9" />


</div>

---

## Table of Contents

- [Features](#features)
- [Installation](#installation)
- [How to Use](#how-to-use)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Contributing](#contributing)

---

## Features

GitStreakWidget is purpose-built for developers who care about consistency. Every feature is designed to be lightweight, fast, and unobtrusive.

| Feature | Description |
|---|---|
| **Fresh by itself** | Checks GitHub about every 15 minutes until today counts, then about once an hour, and again when you open the app |
| **Native widget** | Streak, today's contributions and the last 7 days. Resizable, with a manual refresh button and the time of the last update |
| **Dashboard** | Your streak, the time left today, a full year of contributions, longest streak and totals |
| **Clear errors** | Says when you are offline or when your token expired, instead of silently showing old numbers |
| **Frictionless setup** | Only your GitHub username. A Personal Access Token is optional, for private contributions |
| **Secure storage** | Username and token are encrypted on your phone (EncryptedSharedPreferences) and removed when you sign out |

---|---|
| **Real-time Tracking** | Fetches your current and historical contribution streak using accurate GraphQL analysis |
| **Native Widget** | A 3×2 home screen widget that refreshes automatically in the background, complete with a **manual refresh** button |
| **Premium UI** | A sleek, modern dashboard featuring abstract contribution grids, built with Material 3 and Jetpack Compose |
| **Frictionless Setup** | Enter your GitHub username (Personal Access Token is optional for private repos) |
| **Optimized Battery** | Engineered for minimal battery drain using WorkManager, which cleans up completely upon widget removal |
| **Secure Storage** | Uses EncryptedSharedPreferences to safely store and automatically wipe credentials |

---

## Installation

GitStreakWidget is distributed as a standalone APK during its independent release phase. Follow the steps below to install it on any Android device.

> **Note:** Since the app is self-signed and distributed outside the Play Store, you may encounter security prompts during installation. These are expected and safe to proceed through.

**Step 1 — Download**

Navigate to the [Releases](https://github.com/danycli/GitStreakWidget/releases) page and download the latest `GitStreak_v1.2.apk`.

**Step 2 — Allow Unknown Sources**

On your Android device, open the downloaded file. If prompted, grant permission to **Install from Unknown Sources** via your browser or file manager settings.

**Step 3 — Install**

Tap **Install**. If Google Play Protect displays a warning, select **Install Anyway** — this warning appears because the app is self-signed, not because it is harmful.

**Step 4 — Launch**

Once installed, open GitStreak from your app drawer and follow the [setup steps below](#how-to-use).

---

## How to Use

Getting started takes under a minute. The app guides you through three simple steps.

### Step 1 — Login

Open the app and enter your GitHub username. A Personal Access Token (classic, scope `read:user`) is optional. You only need it to count private contributions that your public profile does not show.

```
GitHub username  →  [ yourusername ]  →  [ Start tracking ]
```

<!-- Replace with actual screenshot -->
<div align="center">
<img width="270" height="540" alt="image" src="https://github.com/user-attachments/assets/16c40e11-10bb-421b-8124-84032d177e2e" />

</div>


---

### Step 2 — Dashboard

Your current streak, today's contributions and the past year are on the dashboard. Pull down to refresh, or tap a day in the graph to see its count.

<!-- Replace with actual screenshot -->
<div align="center">
<img width="270" height="540" alt="image" src="https://github.com/user-attachments/assets/aaa94a16-7ad6-41a8-b9b4-c9f18c5cad77" />

</div>

---

### Step 3 — Add the Widget

Tap **Add to home screen** in the app, or place it yourself:

```
Long-press Home Screen  →  Select "Widgets"  →  Find "GitStreak"  →  Drag to Screen
```

<!-- Replace with actual screenshot -->
<div align="center">
<img width="270" height="540" alt="image" src="https://github.com/user-attachments/assets/3c718f46-e029-43f7-9087-411a1f34c17e" />

</div>

---

## Tech Stack

| Layer | Technology |
|---|---|
| **Language** | Kotlin |
| **Main App UI** | Jetpack Compose + Material 3 |
| **Widget Layer** | RemoteViews (XML AppWidgets) |
| **Networking** | OkHttp + JSON parsing |
| **Background Sync** | WorkManager |
| **Concurrency** | Kotlin Coroutines |
| **Storage** | EncryptedSharedPreferences |

---

## Architecture

GitStreakWidget blends **Compose** for the modern app experience with highly optimized classic Android components for reliable background processing.

```
app/src/main/java/com/danycli/gitstreakwidget/
├── MainActivity.kt          # Hosts the Compose screens
├── WidgetConfigActivity.kt  # Opened by the launcher when a widget is added
├── GitWidget.kt             # AppWidgetProvider and the widget's designs
├── GitStreakWorker.kt       # WorkManager jobs
├── StreakSync.kt            # The one refresh path that app, widget and worker share
├── StreakStore.kt           # Account and latest data, encrypted
├── StreakRepository.kt      # GitHub GraphQL, public profile, fallback API
├── StreakData.kt            # Streak calculation
└── ui/                      # Dashboard, login, contribution graph
```

Asynchronous networking is handled entirely with **Kotlin Coroutines**, keeping the main thread free and the UI responsive. Removing the last widget stops all background work. Your account stays until you sign out in the app.

**Where the data comes from:** with a token, GitHub's GraphQL API. Without one, the public contribution graph on github.com. If github.com does not answer, your username is sent to the public [github-contributions-api](https://github.com/grubersjoe/github-contributions-api) as a fallback.

---

## Contributing

Contributions are welcome — whether it's a new widget style, improved data visualization, or a bug fix.

**Getting Started**

```bash
# 1. Fork the repository and clone your fork
git clone https://github.com/your-username/GitStreakWidget.git

# 2. Create a feature branch
git checkout -b feature/your-feature-name

# 3. Make your changes and commit with a clear message
git commit -m "feat: add weekly heatmap widget style"

# 4. Push your branch
git push origin feature/your-feature-name

# 5. Open a Pull Request on GitHub
```

**Guidelines**

- Keep commits atomic and well-described.
- Follow existing code style and architecture patterns.
- Add comments where behavior may not be immediately obvious.
- Test your changes on a physical device or emulator before opening a PR.

---

<div align="center">

Built for developers, by a developer.  
If you find GitStreakWidget useful, consider leaving a star on the repository.

![GitHub Stars](https://img.shields.io/github/stars/danycli/GitStreakWidget?style=for-the-badge&logo=github&logoColor=white&labelColor=161B22&color=238636)

</div>
