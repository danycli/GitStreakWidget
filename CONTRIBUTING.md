# Contributing to GitStreak

Thanks for helping! Bug reports, ideas, translations and code are all welcome.

**New here?** Pick a [good first issue](https://github.com/danycli/GitStreakWidget/issues?q=is%3Aissue+is%3Aopen+label%3A%22good+first+issue%22) and leave a comment so nobody does the same work twice. For anything big, open an issue before you start.

## Set up

1. Fork and clone the repository.
2. Open it in Android Studio and let Gradle sync.
3. Run the `app` configuration. Debug builds install next to the released app, so you keep your real widget.

You don't need a token or a signing key to build and run the debug version.

## Before you open a pull request

```bash
./gradlew testDebugUnitTest lintDebug
```

- Keep each pull request to one change.
- Put text that users see in `app/src/main/res/values/strings.xml`.
- If the look changes, add a screenshot. Check the widget in more than one size.
- Never commit tokens, keys or `key.properties`.

## Where things are

| To change | Look in |
|---|---|
| The widget | `GitWidget.kt`, `res/layout/widget_*.xml` |
| The app's screens | `ui/` |
| When it refreshes | `StreakSync.kt`, `GitStreakWorker.kt` |
| How it reads GitHub | `StreakRepository.kt` |
| How a streak is counted | `StreakData.kt` |

Questions? Ask in [Discussions](https://github.com/danycli/GitStreakWidget/discussions).
