# InputA Project Guide

This file is the shared repository guide for human contributors and coding agents. It records architecture, commands, workflow conventions, and implementation constraints.

## Repository status

This repository contains an Android app under `android/` and a React web client under `web/`. The previous unrelated web client and its Node backend were removed in 0.4.0; the current `web/` app is the focused InputA learning client.

`android/PLAN.md` is the original design brief, not documentation of the current code. It proposes a multi-module layout (`core/design`, `core/data`, `feature/*`) and Room/DataStore/Coil; the shipped app is a single `:app` module that uses SharedPreferences and a hand-written image loader. Trust the code and this file over PLAN.md.

## Build and verification

Use the Android commands for app changes and the Web commands for client or proxy changes. See [Development workflow](#development-workflow) for worktree and PR requirements.

Run from `android/`. Requires JDK 17 and an Android SDK with API 37 (min SDK is 26). On Windows use `gradlew.bat`, or `./gradlew` from Git Bash.

```bash
cd android
./gradlew :app:compileDebugKotlin
./gradlew :app:assembleDebug
./gradlew :app:installDebug        # device or emulator must be attached
./gradlew :app:lint
./gradlew :app:testDebugUnitTest   # Android currently has no unit test sources
./gradlew :app:assembleRelease     # needs android/keystore.properties
```

`keystore.properties` is gitignored and expects `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Never commit it, the keystore, or real LingQ credentials.

Run Web commands from `web/`. Requires Node.js 24 and npm.

```bash
cd web
npm ci
npm run dev
npm run typecheck
npm run lint
npm test
npm run test:server
npm run test:e2e        # first run: npx playwright install chromium
npm run build
npm start               # serves web/dist and the proxy
```

Web Playwright uses Chromium by default. Set `PLAYWRIGHT_CHANNEL` to use a locally installed channel such as `msedge` or `chrome`.

## Development workflow

Read-only tasks can use the main checkout. For file changes, check `git status` and `git worktree list`, fetch `origin/main` from the main checkout, then reuse the matching worktree or create a short-lived branch from the latest origin/main with its sibling worktree. Work and verify inside that worktree. Keep unrelated changes out of the task.

Use `<type>/<short-kebab-summary>` for branches and `InputA-worktree-<type>-<short-kebab-summary>` for directories. Use lowercase ASCII and reserve versions, usernames, and issue numbers for other metadata. Give parallel tasks distinct worktrees and non-overlapping ownership. Assign shared interfaces, design tokens, build configuration, versions, and CI to one owner at a time.

```bash
git fetch origin
git worktree add ../InputA-worktree-fix-example -b fix/example origin/main
```

Use Conventional Commits for commits and PR titles. Format them as `<type>(<scope>): <summary>`, omitting the scope for repo-wide changes. Types are `feat`, `fix`, `refactor`, `docs`, `test`, `perf`, `build`, `ci`, and `chore`. Keep each commit focused and its summary lowercase, imperative, and roughly 72 characters or fewer with no trailing period. When needed, explain why in the body after a blank line and reference issues in the footer (`Refs #12`). Mark breaking changes with `!` and a `BREAKING CHANGE:` footer.

### Local Android Debug integration

Use the long-lived local branch `build/debug-integration` in `A:\GITHUB_MY_REP\InputA-worktree-build-debug-integration` for the latest combined Debug APK. Reuse this worktree across builds. Keep it local with no upstream. Never push it, open a PR from it, merge it into `main` or a task branch, or base new work on it.

1. Check `git worktree list`, the integration worktree's `git status`, and the intended source branches. Preserve uncommitted work. Commit fixes in the owning task worktree before integrating them.
2. In the clean integration worktree, merge the selected local branch tips one at a time. Check which changes are already present, including squash merges. Resolve integration conflicts here and keep feature changes in their owning branches.
3. From its `android/` directory run `gradlew.bat :app:assembleDebug` on Windows or `./gradlew :app:assembleDebug` in Git Bash. Verify `app/build/outputs/apk/debug/app-debug.apk` after a successful build. Report the integration SHA, included branch tips, APK path, and checks performed.
4. Keep the integration branch and worktree after testing. Each source branch still requires its own verification and PR for delivery to `main`.

### Delivery to main

Follow these steps for code and documentation changes unless the maintainer explicitly requests local-only work. The local Debug integration workflow above is exempt.

1. Verify the task in its worktree, check `git status`, stage only task files, commit on the task branch, and push it to `origin`. Record the head SHA. Never commit directly to `main`.
2. Open a PR targeting `main`, normally for one issue. Complete the English template sections `Summary`, `Changes`, `Test plan`, `Screenshots or recordings`, `Risks and compatibility`, and `Checklist`. Remove template comments and record only checks backed by evidence. Use English issue forms unless the contributor chose Simplified Chinese.
3. Apply `bug`, `enhancement`, `documentation`, or `accessibility` as appropriate. Use `help wanted` or `good first issue` only at the maintainer's direction, and `duplicate`, `invalid`, or `question` only after triage. Assign the PR and linked issue to the planned `vX.Y.Z` milestone and the `Languages Learning` project. Set the project fields below. Create a missing milestone only for approved release scope.
4. After a scope change or history rewrite, recheck the title, metadata, and `Pre-merge checklist`. Coordinate any rewrite of a reviewed branch and use `--force-with-lease` when agreed. Preserve PR numbers and coordinate before renaming or deleting active PR branches.
5. Confirm CI and branch protection for the current head. Squash-merge only after all gates pass, using `gh pr merge <number> --squash --match-head-commit <sha>`. If planning or permissions block a gate, complete the available steps and report what is pending before merge.
6. Verify the PR is `MERGED` and its merge commit is on `origin/main`. Delete the remote task branch if it still exists, run `git fetch origin --prune`, and verify the branch and tracking ref are gone. Retain the clean local worktree and branch unless the maintainer requests cleanup. Verify the squashed content before forcing local branch deletion.

Use English headings and labels in PR reviews, with Chinese explanations and inline comments. Keep outstanding merge gates in the `Pre-merge checklist`.

### Release and project planning

- Android release versions come from `android/app/build.gradle.kts`. Bump `versionName` and `versionCode` together and update both README badges. Increase `versionCode` by one per release. In SemVer `0.x`, use minor releases for features or user-visible behavior changes and patches for backward-compatible fixes. Web has no independent release version.
- Use `chore(release): bump to X.Y.Z (versionCode N)`, tag and milestone `vX.Y.Z`, and release title `InputA X.Y.Z`. Close the milestone after tagging and move unfinished work to the next release.
- In `Languages Learning`, set **Priority** to P0 for blockers, P1 for current-milestone work with a workaround, or P2 for deferrable work. Set **Size** from XS (up to two hours) through S (half a day), M (one to two days), L (three to five days), and XL (over a week, split before starting). Set **Estimate** in hours.
- Set **Iteration**, **Start date**, and **Target date**, with the target within the assigned 14-day iteration. Iterations start on Sunday. Add an iteration when none is current and move unfinished items forward.

## Architecture and implementation constraints

**Single Activity, manual navigation.** `MainActivity` owns a `Screen` sealed interface plus `NextTab` selection; there is no Navigation-Compose. `CurrentLesson` and `CurrentCourse` are singleton `StateFlow` holders that carry the user's selection into `LessonViewModel`/`ReaderViewModel`. `Shell` records page content into a `GraphicsLayer` so the frosted bottom bar can blur the live content (real `BlurEffect` only on API 31+).

**Android page headers.** Pass the scroll distance to `PageScaffold` through `scrollOffset`. The glass surface fades in over the first 64 dp. Reader uses a transparent, single-line header. Only Home enables `showLanguage`. Explore and Vocabulary share `SearchPageScaffold`. Use system Back for navigation. Home and Explore reuse loaded lists on tab changes and offer pull-to-refresh. Home recommendations and Explore results use ascending natural title order.

**MVVM convention.** Each feature has a `@HiltViewModel` with a nested `State` data class and a `MutableStateFlow<State>`; screens collect it with `collectAsStateWithLifecycle` and get the ViewModel via `hiltViewModel()` (imported from `androidx.hilt.lifecycle.viewmodel.compose`, not the older navigation-compose package). Hilt bindings are minimal: `core/data/AppModule.kt` provides `Json` and `OkHttpClient`; everything else is constructor-injected singletons.

**LingQ learning data.** Lessons and dictionary hints come from `https://www.lingq.com/` via `LingqApi`. The external services below handle translation, AI explanations, and optional speech synthesis. LingQ's responses have no public schema and mix camelCase with snake_case, so parsing is intentionally lenient: the `JsonObject.string/int/double/bool/obj/array()` helpers in `Models.kt` try several key aliases and return null instead of throwing, and `unwrapSingle`/`collectObjects` unwrap DRF wrappers such as `{results:[...]}`. Preserve that tolerance when adding endpoints. Failures surface as `ApiException(code, message)`.

**Local-first word state.** `LocalWordStore` (SharedPreferences, one map per language) and the Web `words` IndexedDB store are the source of truth for word status: `-1` ignored, `0` known, `1..4` LingQ proficiency. This state is deliberately never written back to LingQ. Vocabulary, review, stats, home counters, and lesson Total/Unique/New are computed locally — `computeLessonWordStats` combines the local record map with cached lesson text (`LessonTextCache`); server-provided counts are only fallbacks when no text is cached. Do not "fix" this by syncing LingQ cards/known-words endpoints. Other local stores: `BookmarkStore`, `PlaylistStore`, `LastLessonStore`, `ImportHistoryStore`, `LocalLessonStore`, `AiWordCacheStore`, `SettingsStore`; session/token and AI credentials live in `EncryptedSharedPreferences` via `SessionStore`.

**Android guest sessions.** Guest import uses `LocalLessonStore` and local tokenization for pasted text and files. Keep guest lessons, word states and notes separate from account data. `SessionStore` retains the most recent encrypted token after sign-out for explicit revalidation. Forget removes the remembered credentials.

**Reader records.** `LessonCompletionStore` stores reversible local completion overrides by language and lesson ID. `WordNotes` stores notes by language and term, and merges linked terms into bidirectional groups. The word popup can request an explicit translation target even when automatic translation is disabled.

**Language-scoped lesson selection.** LingQ lesson IDs live under `/api/v3/{lang}/…`, so no API call may use a lessonId from another language namespace. Per-language prefs buckets: `LocalWordStore`, `BookmarkStore`, `LastLessonStore`, `ImportHistoryStore`, `PlaylistStore`, and `LessonTextCache` (keyed `lang:id`). `LocalLessonStore` keeps all custom lessons but Lessons UI / open paths filter to the active language. `CurrentLesson` / `CurrentCourse` are process-wide memory holders — `HomeViewModel.selectLanguage` must `clear()` them and stop `LessonPlayer` when the active language changes. Switching language only swaps buckets; word status, daily-goal counters, last-lesson cards, import history, and playlists for other languages are preserved and restored when switching back.

**Web client and proxy.** `web/` is a Vite/React SPA with React Query, React Router, IndexedDB, and Zod. `AuthContext` keeps the LingQ Token only in memory; reloading requires signing in again. `server/proxy.mjs` is shared by Vite and the production Node static server. It forwards a strict route/method/query allowlist to the fixed `https://www.lingq.com` origin, accepts only password-login POST bodies, strips cookies, disables redirects, and never exposes arbitrary upstream URLs. The Web proxy is an approved stateless transport exception, not permission to add a business backend or database.

**Web offline sessions.** The signed-out tour and login page link to an offline document with its own router basename, guest IndexedDB database and preferences. Never send guest content to the account proxy or remote speech providers. Production caches only the build's static assets and HTML shell. Keep Android archive validation, language checks, preview and additive restore in sync with the mobile formats.

**Web import.** Save imported text and history locally under the active language. Never send articles to LingQ or proxy arbitrary URLs. Browser URL reads use credential-free HTTPS.

**Reader text pipeline.** Android uses `LingqApi.sentences()` and aligns server tokens before local tokenization. Web uses `parseSentences` for primitive/keyed/nested/token-only responses, then `domain/tokenize.ts` with `Intl.Segmenter` for dictionary languages (`zh`, `ja`, `th`, `ko`, `lo`, `km`, `my`, `yue`) and a Unicode word-boundary regex for spaced scripts. `ReaderPage` renumbers sentence indices, guards stale meaning requests, and measures real DOM layout for page breaks.

**Audio.** `MediaPlayer` fails on LingQ's remote URLs (`error -38`), so `LessonPlayer` and `WordPronouncer` always download through `AudioDownloader` (OkHttp → `cacheDir`) before playing. `AudioDownloader` sends `Authorization` only to LingQ API hosts; S3 rejects it as a malformed AWS signature. Word pronunciation tries LingQ TTS first and falls back to system `TextToSpeech`. Daily reminders use `AlarmManager` + `ReadingReminderReceiver` (rescheduled on boot).

**AI.** `AiClient` talks to a user-configured OpenAI-compatible `{baseUrl}/chat/completions` endpoint (base URL, key, model encrypted in `SessionStore`); requests are non-streaming. Word explanations return fixed `[MEANING]`/`[GRAMMAR]`/`[USAGE]`/`[EXAMPLES]` sections that `AiWordSheet` renders, and are cached by learning language + output language + word. LingQ's own Lynx API is not used. **Speech synthesis** for Import read-aloud is selected in Settings (`SpeechEngine` in `SettingsStore`): default **System TTS** (`SystemTtsClient`, on-device `TextToSpeech`, cache under `cacheDir/system_tts`) or optional **MiMo** (`MimoTtsClient` posts to the fixed `https://api.xiaomimimo.com/v1/chat/completions`, MiMo Speech Synthesis v2.5, non-streaming Base64 WAV, `api-key` from `SessionStore`, cache under `cacheDir/mimo_tts`). `SpeechSynthesizer` routes by the chosen engine; MiMo key is only required when MiMo is selected. Never send the LingQ `Authorization` header to the MiMo host.

**Design and localization.** The component layer is [Miuix](https://github.com/compose-miuix-ui/miuix) (`top.yukonga.miuix.kmp` 0.9.4, HyperOS styling), wrapped by `NextTheme` in `core/design/Theme.kt`: it builds a Miuix `Colors`/`TextStyles` from the LingQ palette and type scale, then keeps `MaterialTheme` only as a fallback for icons/ripple/typography consumers. Screens and sheets go through `miuix-ui` (`Card`, `Button`, `BasicComponent`, `SmallTopAppBar`, `TextField`, `Switch`, `Slider`, `Scaffold` plus `OverlayBottomSheet`/`OverlayDialog`/`OverlayListPopup`); do not add new hand-drawn list rows, scrim sheets, or dialogs. Keep overlays inside a Miuix `Scaffold` so they have a popup host. Domain rows that need a cover thumbnail (for example `LessonListRow`) stay custom layout but still sit inside Miuix scaffolds. Miuix reads text styles by role — `BasicComponent` titles use `headline1`, summaries `body2`, `TextField` uses `main` — so the mapping in `lqMiuixTextStyles()` must stay role-based, not visual-size-based.

`miuix-blur` is deliberately not a dependency: it declares minSdk 33 while the app supports 26, and frosted surfaces use the app's own `GraphicsLayer` capture. Also note the app's Kotlin/Miuix constraint: miuix 0.9.4 artifacts are compiled with Kotlin 2.4, so the toolchain is Kotlin 2.4.20 and KSP 2.3.15.

All visual tokens live in `core/design`: `LqColors`, `LqSpace`, `LqRadius`, `LqType`, custom `LqIcons`, and the shared wrappers (`PrimaryButton`, `SecondaryButton`, `LqIconButton`, `LqSearchField`, `LqChip`, `LqSectionHeader`, `LqEmptyState`, `LqErrorState`, `LqLoading`, `LqProgressBar`, `LqLevelBadge`, `LqAnimatedCount`, `FrostedBottomBar`). The theme is dark-only. UI text uses the custom `Text` wrapper in `Localization.kt`, which translates through the English→Chinese map in `LocalAppLanguage` (app language setting is `en`/`zh`); Miuix components that take a `String` need the text pre-translated (see `localized()`); use `RawText` for content that must not be translated (lesson titles, words, meanings, AI output). There is no `strings.xml` besides `app_name`. Images use the small OkHttp/BitmapFactory loader in `RemoteImage.kt`, not Coil.

## Conventions and pitfalls

- Code comments and `PLAN.md` are written in Chinese; user-visible strings are English keys translated by the dictionary. Add a translation entry whenever you add UI text, otherwise Chinese mode shows the English key.
- Coroutines: `runCatching` swallows `CancellationException`. Rethrow cancellation (see `ExploreViewModel.fetch`) and guard stale writes with `collectLatest` or generation counters; otherwise an old request can overwrite newer state.
- Keep the status encoding consistent: local storage uses `0` for known, while the vocabulary UI uses `5` for known and maps it back (`VocabularyViewModel.updateStatus`).
- Word popup content: `WordMeanings.dictionary()` keeps LingQ's `hints/search` result exactly as before, and `WordMeanings.translation()` produces the extra last line. `WordTranslator` only uses the Youdao dictionaries (`ec`/`jc`/`kc`, which return Chinese) when the target language is `zh`, and always falls back to Bing; `SettingsStore.autoTranslate` toggles that line and `effectiveTranslationLanguage()` picks its language. Do not replace the dictionary list with the translation or hardcode the `hints/search` locale.
- Sentence translation goes through the same switch and the same target language: long-pressing a sentence calls `ReaderViewModel.translateSentence` → `WordMeanings.sentence()` → `WordTranslator.translateSentence()` (Bing only, no dictionary), and the result renders in `SentenceTranslationSheet`. The sheet intercepts back and scrolls internally; keep both when editing it.
- Android sends translation text to `dict.youdao.com` or `cn.bing.com`, AI text to the configured OpenAI-compatible URL, and preview audio synthesis text to `api.xiaomimimo.com` only when MiMo is selected. `autoTranslate` defaults to on. Keep the Word Popup and Speech synthesis settings disclosures in sync with these destinations.
- Cache keys are `kind|source|target|normalized input` and are skipped when the source language is unknown; never key a translation cache on `hashCode()`, and never drop the source language. Long text is split on sentence boundaries (`CHUNK_CHARS`, at most `MAX_CHUNKS`) instead of being truncated silently, and `WordTranslator.translateSentenceResult()` returns `SentenceResult.TooLong` so the sheet can say `Text is too long to translate` rather than showing a partial translation as if it were complete.
- Do not introduce a self-hosted backend, a configurable LingQ origin, or plaintext credential storage. Login supports both username/password and a pasted LingQ token; the token stays encrypted and is never logged.
