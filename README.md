<div align="center">

# InputA

[English](README.md) | [简体中文](README.zh-CN.md)

![Platform](https://img.shields.io/badge/platform-Android%20%7C%20Web-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)
![UI](https://img.shields.io/badge/UI-Miuix%200.9.4-FF6900?logo=jetpackcompose&logoColor=white)
![Hilt](https://img.shields.io/badge/DI-Hilt-2C4F7C)
![OkHttp](https://img.shields.io/badge/HTTP-OkHttp-3E4348)
![kotlinx.serialization](https://img.shields.io/badge/JSON-kotlinx.serialization-7F52FF)
![MVVM](https://img.shields.io/badge/architecture-MVVM-6E4AFF)
![Gradle](https://img.shields.io/badge/Gradle-9.6-02303A?logo=gradle&logoColor=white)
![JDK](https://img.shields.io/badge/JDK-17-007396?logo=openjdk&logoColor=white)
![SDK](https://img.shields.io/badge/compile%2Ftarget%20SDK-37-3DDC84)
![minSdk](https://img.shields.io/badge/minSdk-26-3DDC84)
![version](https://img.shields.io/badge/version-0.6.2-blue)
![License](https://img.shields.io/badge/license-MIT-3DA639)

An unofficial, local-first [LingQ](https://www.lingq.com/) reader. The Android app provides the full feature set; the React web app focuses on the core learning loop: login, home, explore, lesson/course previews, reading, local vocabulary, and flashcard review.

</div>

> This is a personal-use client that talks directly to LingQ's internal API. It is not affiliated with LingQ, and the API may change without notice. A LingQ account is needed for online lessons. Android also supports guest reading.

## Features

- **Sign in** with a LingQ username/email and password, paste an API token, or select the last account. The login screen offers Forget to remove the remembered account.
- **Android guest mode** — continue without signing in, import text or files, and search local lessons. Guest lessons, word status and notes are kept apart from signed-in records.
- **Home** — local word counts, the last lesson with audio controls, Continue Studying, LingQ Mini Stories and Guided Courses by level.
- **Android navigation** — tap the avatar for profile details and the language below Home to switch languages. Use system Back to return. Explore and Vocabulary hide search and filters as you scroll down and restore them when you reverse direction. Pull down to refresh Home or Explore.
- **Explore** — shelf browsing, search, level filtering, and provider filters (LingQ, Netflix, TED, …), all from LingQ's library. Tap See all to open a group. The All courses page loads more as you scroll.
- **Lesson preview and course view** — cover, description, word totals, audio duration, lesson list, bookmark, playlist, and review entry points.
- **Reader** — Page, Sentence, and Scroll modes; tap any word for dictionary meanings, pronunciation, status changes, and an AI explanation; real layout-based page breaks; adjustable font size, line height, word spacing, and paragraph spacing; lesson audio with seek and auto-TTS.
  The word popup shows one LingQ meaning by default and labels translation sources. It supports notes, selectable translation languages and linked meanings across languages. The reader offers a reversible completion action at the end of a lesson.
- **Vocabulary and review** — a local word list with search and All / Inputa / Known / Ignored filters, status editing, meanings on demand, and self-graded flashcard review.
- **Stats** — known words, learning words, words read, daily goal progress, and words learned today, computed from your local records.
- **Playlist** — a device-local audio queue with the built-in player.
- **AI tools** — word explanations and a tutor chat using your own OpenAI-compatible endpoint.
- **Android import** — create lessons from an article URL or pasted text through LingQ's import API, with an optional MiMo TTS read-aloud preview before importing.
- **Daily reminder** — a local notification at a time you choose.
- **English / Chinese interface**, plus AI explanations in English, Chinese, Japanese, or Korean.

## Tech stack

| Layer | Choice |
| --- | --- |
| Language | Kotlin 2.4.20 |
| UI | Jetpack Compose + [Miuix](https://github.com/compose-miuix-ui/miuix) 0.9.4 (HyperOS), LingQ dark tokens in `core/design` |
| Architecture | Single Activity, MVVM, StateFlow |
| DI | Hilt |
| Networking | OkHttp, hand-written LingQ API client |
| JSON | kotlinx.serialization |
| Local storage | SharedPreferences + EncryptedSharedPreferences |
| Audio | MediaPlayer with an OkHttp download cache, system TextToSpeech fallback |
| Build | Gradle 9.6, AGP 9.4, JDK 17, compile/target SDK 37, min SDK 26 |

There is intentionally no Room, Navigation-Compose, or Coil dependency; the app keeps its own small stores and loaders.

## Data and privacy

- There is **no business backend or database**. Android talks directly to `https://www.lingq.com/`; Web uses a minimal same-origin forwarding proxy because LingQ does not allow browser CORS access.
- Android keeps the LingQ token in `EncryptedSharedPreferences`. Signing out retains the last encrypted token for explicit sign-in until you choose Forget. Web keeps it only in memory and requires signing in again after a reload. Neither client logs it.
- Vocabulary status, bookmarks, playlist, last lesson, reading settings, and the AI explanation cache stay on the device.
- Passwords are only used to request a token and are not persisted.
- AI requests go to the OpenAI-compatible endpoint **you** configure.
- The Import screen's read-aloud preview sends the pasted text to Xiaomi MiMo TTS (`api.xiaomimimo.com`) using **your own** MiMo API key. It only runs when you tap generate; the key is stored encrypted and cleared when you sign out.
- Translation sends the tapped word, long-pressed sentence, vocabulary card, or revealed review card to Youdao (`dict.youdao.com`) or Bing (`cn.bing.com`). It is on by default and can be turned off in Settings → Word Popup; after that, text stays on the device.

Word statuses are local-first on purpose: the app does not write them back to LingQ, so the vocabulary and counts shown here can differ from your LingQ account stats.

## Build and run

Requirements: JDK 17, Android SDK with API 37, and a device or emulator running Android 8.0 (API 26) or newer.

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

On Windows, use `gradlew.bat`, or `./gradlew` from Git Bash.

Release builds read signing values from `android/keystore.properties` (gitignored):

```properties
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

```bash
cd android
./gradlew :app:assembleRelease
```

### Web

Import pasted text, HTTPS articles, TXT, Markdown or HTML into this browser only. Manage playlists and offline local lessons under Lessons. Requires Node.js 24. Full Web setup, deployment, and test instructions are in [web/README.md](web/README.md).

```bash
cd web
npm ci
npm run dev
```

```bash
cd web
npm run typecheck
npm run lint
npm test
npm run test:server
npm run test:e2e
npm run build
npm start
```

## Project layout

```text
android/
  app/src/main/kotlin/com/inputa/next/
    MainActivity.kt        # single Activity, manual screen navigation
    core/data/             # LingQ API client, models, session and local stores
    core/design/           # NextTheme + Miuix wrappers, LingQ tokens, icons, localization, image loader
    core/media/            # audio download/playback and pronunciation
    core/notify/           # daily reading reminder
    feature/               # auth, home, explore, lesson, course, reader, vocabulary,
                           # review, stats, playlist, imports, chat, settings, languages
  app/src/main/res/        # manifest, launcher assets, theme
web/
  src/                     # React features, API parsers, domain and local storage
  server/                  # allowlisted LingQ proxy and Node static server
  e2e/                     # Playwright learning-loop tests
```

## Limitations

- LingQ's internal API is undocumented; fields and quotas can change and break features.
- Android has no automated tests; CI builds the debug APK for pull requests and pushes to `main`. Web has parser/domain tests, proxy allowlist tests, browser tests, and a production build in CI.
- The Web first release excludes AI, reminders, and Android/Web synchronization.
- The UI is dark-theme only. Screens use the shared Miuix layer (`Scaffold`, `Card`, `BasicComponent`, overlays); do not add new hand-drawn rows or dialogs.
- AI features require your own OpenAI-compatible base URL, API key, and model.

## Contributing

Commit, review, development, and release rules are enforced by review only. See [CONTRIBUTING.md](CONTRIBUTING.md) for contributor requirements and [AGENTS.md](AGENTS.md) for the canonical branch/worktree, PR follow-up, and architecture rules.

- Commits and PR titles follow [Conventional Commits](https://www.conventionalcommits.org/): `type(scope): summary`, with a lowercase imperative summary and no trailing period.
- Types: `feat`, `fix`, `refactor`, `docs`, `test`, `perf`, `build`, `ci`, `chore`.
- Branch names use `type/short-kebab-summary`, for example `feat/sentence-translation` or `ci/android-debug-build`. Do not put versions, usernames, or issue numbers in branch names. Branch from the latest `origin/main`, keep active development short-lived, and retain merged local branches by default.
- Every code or documentation change uses a matching branch-specific worktree named `<repository>-worktree-<type>-<short-kebab-summary>`. Develop and commit inside that worktree; reserve the main checkout for synchronization, integration review, and administrative work. Local worktrees are retained after merge unless cleanup is explicitly requested. See [Local development worktrees](AGENTS.md#local-development-worktrees).
- Scopes are code areas (`android`, `web`, `data`, `reader`, `explore`, `review`, `vocabulary`, `settings`, `design`), never versions. Releases use `chore(release): bump to X.Y.Z (versionCode N)`.
- Keep one logical change per commit; do not mix features, fixes, docs, and build-environment tweaks.
- Complete the required change lifecycle: synchronize, branch, create the worktree, verify, commit, push, open a PR, wait for CI, squash-merge, and delete the remote branch. Keep the local worktree and branch unless cleanup is explicitly requested. Never commit directly to `main`. See [Mandatory change workflow](AGENTS.md#mandatory-change-workflow).
- The repository allows squash merges, so the PR title becomes the headline on `main` and must follow the same format.
- After opening a PR, complete the English template and set semantic labels, the `vX.Y.Z` release milestone, and the `Languages Learning` project fields. Recheck this metadata after scope-changing pushes. See [PR follow-up checklist](AGENTS.md#pr-follow-up-checklist).
- Parallel agents must use separate branches and worktrees with non-overlapping files; each agent verifies and records only their own results.
- Versions are SemVer while the app is `0.x`: minor bumps for features or behavior changes, patch bumps only for fixes. Bump `versionName` and `versionCode` together and update the README badges in the same commit.
- Tags and releases use `vX.Y.Z` (release title `InputA X.Y.Z`); milestones use the same `vX.Y.Z` title and are closed after tagging.

## License

MIT — see [LICENSE](LICENSE).
