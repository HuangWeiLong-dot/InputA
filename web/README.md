# InputA Web

Signed-out visitors enter an English, scroll-driven Three.js tour at `/`. Use **Sign in** to skip the tour or visit `/login` directly. Without WebGL the introduction stays static and sign-in remains available. Signed-in visitors go straight to their learning home.

React + TypeScript web client for the InputA core learning loop. It mirrors the Android app's local-first behavior while keeping the first release focused on login, home, library search, lesson/course previews, reading, vocabulary, and flashcard review.

## Offline reading

Choose **Read offline** from the tour or **Continue offline** from login. The root deployment exposes `/offline/`. Account and offline libraries use separate IndexedDB databases. Switch languages from the header. Import pasted text, TXT, Markdown or HTML, save notes, link words, review vocabulary and attach WAV audio. Speech requires an installed local voice. This mode makes no LingQ or translation API calls.

Run a production build and open it once over HTTPS or localhost. After the service worker installs, revisit the offline URL without a network connection. Vite development mode does not install this cache. Clearing site storage deletes local data.

In offline Settings, preview and import Android lesson ZIP v1 or library ZIP v2, and learning records JSON v1. Select the matching language first. Existing entries take precedence. Export each language separately. Limits are 16 MiB per manifest, 64 MiB per WAV and 128 MiB per archive including expanded data. Pronunciation clip files are preserved for export. Web speech uses installed voices. Reading positions and completion are not part of Android's backup format.

## Requirements

- Node.js 24
- npm

## Development

```bash
npm ci
npm run dev
```

Open the local URL printed by Vite. The development server includes the same allowlisted LingQ proxy used by production.

### LingQ connectivity

Use `npm run dev` or `npm start` so Node loads the ignored `web/.env` and honors environment proxies. A desktop system proxy is not automatically inherited. If your network requires one, set `HTTPS_PROXY` to your trusted HTTP proxy URL and `NO_PROXY=localhost,127.0.0.1,::1` in that file and restart. Never put credentials in client-side variables. An unauthenticated GET to `/api/lingq/api/v3/profiles/` normally returns 401 JSON when the upstream is reachable. A 502 indicates a transport failure.

## Verification and build

```bash
npm run typecheck
npm run lint
npm test
npm run test:server
npm run test:e2e
npm run build
```

Playwright downloads its Chromium build separately:

```bash
npx playwright install chromium
```

To use an already installed browser locally, set `PLAYWRIGHT_CHANNEL` (for example, `msedge` or `chrome`).

## Production

```bash
npm ci
npm run build
npm start
```

The Node server reads `web/dist`, provides SPA routing, and exposes the proxy at `/api/lingq/`. It defaults to `127.0.0.1:4173`; configure `HOST` and `PORT` when deploying.

The server is a stateless static host plus a narrow forwarding proxy, not a business backend. It has no database, cookies, arbitrary upstream URLs, or LingQ write routes. Deploy behind HTTPS and add rate limiting at the reverse proxy before exposing the login endpoint publicly.

## Architecture

```text
web/
  src/
    api/          LingQ client and lenient response parsers
    app/          auth, preferences, shell, local word and audio hooks
    domain/       tokenization, lesson statistics, review transitions
    features/     login, home, explore, lesson, course, reader, vocabulary, review, stats
    i18n/         English interface strings
    storage/      IndexedDB records and localStorage preferences
  server/         allowlisted LingQ proxy and production static server
  e2e/            Playwright learning-loop tests
```

React Query owns remote/server cache state. Word records, bookmarks, cached lesson text, dictionary meanings, and the last lesson live in IndexedDB. Reader preferences, and the selected learning language live in localStorage.

### Dictionary meaning cache

Tapping a word renders its dictionary meaning from IndexedDB before any network request, so a word seen earlier opens instantly, including after a reload. The store is the `meanings` object store keyed by `language + term + target`; `target == ''` holds dictionary meanings, and a non-empty `target` holds the translation line for that output language.

- **Freshness**: an entry older than 7 days (`MEANINGS_TTL_MS`) is still shown immediately and revalidated in the background. A failed revalidation keeps the stored meaning and labels it with its age instead of showing an error.
- **Eviction**: each learning language keeps at most 400 entries (`MAX_MEANINGS_PER_LANGUAGE`); beyond that the oldest `updatedAt` entries are dropped first. Languages never evict each other.
- **Boundary**: the cache stores dictionary text and the translation line only. Word status stays in its own store and is never read or written by this cache.

### Word popup translation line

Settings → Word Popup chooses a translation language (Auto uses English. Existing Chinese interface users keep Chinese as their translation target) and toggles the line (on by default). The same screen states that the word is sent to Youdao (`dict.youdao.com`) or Bing (`cn.bing.com`); turning the switch off keeps text on the device.

- Requests go to the same-origin `/api/translate` endpoint. It accepts a word (up to 200 characters), a source language and one of `zh` / `en` / `ja` / `ko`; it never accepts a provider URL.
- The server uses Youdao dictionaries (`dict.youdao.com/jsonapi`) only when the target is Chinese, and Bing's translator session (`cn.bing.com` / `www.bing.com`, cookies kept per host) as the fallback. When both return text they are merged the same way Android does.
- A failed or empty translation hides the line silently. Translation entries live in the same `meanings` store with the target language in the key and follow the same 7-day TTL and per-language cap.
- Sentence translation is out of scope for this issue.

## Lessons page

The `/lessons` page is backed by three IndexedDB stores added in database version 3:

- **Playlist**: a locally ordered queue per learning language. Each item stores the lesson summary; items can be played (using `useLessonAudio`), moved up/down, or removed. A now-playing card mirrors the reader's audio controls.
- **Local lessons**: title/body written in the editor, stored under negative ids so they never collide with LingQ's positive lesson ids. `/lesson/:id` and `/reader/:id` resolve negative ids from IndexedDB and split sentences locally with `Intl.Segmenter` — no network request is made for them.
- **Import history**: local records for the active language, created atomically with the lesson; rows reopen `/lesson/:id` and the X button removes only the local record.

Word status, bookmarks, cached lessons and meanings stay in their existing stores.

## Local import

Open Lessons → Import lesson. Paste text, select a UTF-8 TXT, Markdown or HTML file, or read a public HTTPS article. Review the extracted text, then save and read. Markdown is treated as plain text. Files and responses are limited to 4 MiB, extracted text to 400,000 characters. The reader needs an existing signed-in session for offline use.

URLs are fetched directly by the browser without credentials or referrer. The static host permits HTTPS connections for this purpose. Redirects, CORS restrictions and script-only sites may require pasting text. No article is sent to the LingQ proxy. Dictionary and pronunciation requests may send the selected word. Clearing site data deletes local lessons and history.

## Authentication and privacy

- Password login exchanges credentials for a LingQ Token; pasted Tokens are also accepted.
- The Token is held only in memory. Reloading the page requires signing in again.
- Passwords and Tokens are never written to localStorage, sessionStorage, IndexedDB, URLs, or logs.
- Browser requests use the same-origin proxy. Images and media load directly from their remote hosts without the Token.
- With the word popup translation line enabled (default on), the tapped word is sent through the same-origin proxy to Youdao (`dict.youdao.com`, Chinese targets only) or Bing (`cn.bing.com`). The Word Popup setting can turn this off.
- Word status is local-first (`-1` ignored, `0` known, `1..4` proficiency) and is never written back to LingQ.
- Clearing browser site data removes local vocabulary, bookmarks, cached lessons, and preferences.

The first release does not synchronize local state with Android or across browsers.

## Current scope

Included:

- Username/password and Token login
- Home counters, continue learning, saved lessons, and shelves
- Explore search and provider filters
- Lesson and course previews
- Page, sentence, and scroll reading modes
- Dictionary meanings, pronunciation, word status, and lesson audio
- Lessons page: language-specific playlist queue, local custom lessons (readable offline), and import history
- Word popup translation line with a selectable target language (Youdao for Chinese targets, Bing fallback; can be turned off)
- Local vocabulary and self-graded flashcard review
- Stats page with a daily goal and streak computed from the local word store
- English/Chinese interface and basic reader preferences
- Custom CSS layer: paste or import a stylesheet, enable/disable, copy or export it; limited to 64 KB and validated as CSS only (no scripts, no `@import`)

Not included yet:

- AI explanations or chat
- PDF, EPUB and DOCX parsing, and reminders
- Android/Web synchronization
- Managed hosting or release automation

LingQ's API is undocumented and may change. This is an unofficial personal-use client and is not affiliated with LingQ.

## GitHub Pages and Render

For the split deployment, create a Render Node 24 Web Service from main with root directory `web`, build command `npm ci`, start command `node server/render.mjs`, auto-deploy enabled and health path `/health`. Configure rate limiting before exposing login. Render serves only health and the existing allowlisted proxy. CORS is restricted to the owner's Pages origin. Every project on that origin shares the browser trust boundary.

Set the repository variable `WEB_PROXY_ORIGIN` to the trusted service HTTPS origin without a trailing slash. This public value is built into the client and receives sign-in requests. Never put secrets there. Select GitHub Actions as Pages source and dispatch Publish Web to Pages on main. Without that variable publishing is skipped. Check the fresh bundle, sign-in, deep-link reload and proxy requests before advertising the site.

The Pages build uses hash routes under the repository subpath. Default builds keep BrowserRouter and the same-origin proxy for npm start.
