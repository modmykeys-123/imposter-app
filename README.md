# IMPOSTER — Online Multiplayer Social Word-Deduction Game

**IMPOSTER** is an authoritative real-time multiplayer party game built with **Kotlin + Jetpack Compose** (Android, portrait mode) and **Node.js + Socket.IO** (backend + WebRTC mesh voice signaling).

---

## 1. Project Folder Structure

```
.
├── app/                                      # Native Android (Kotlin + Jetpack Compose) client
│   ├── build.gradle.kts                      # Dependencies (Compose, Navigation, DataStore, Socket.IO, Stream WebRTC)
│   └── src/main/
│       ├── AndroidManifest.xml               # Permissions & portrait lock
│       ├── java/com/example/
│       │   ├── MainActivity.kt               # Edge-to-edge Navigation Compose host
│       │   ├── config/ServerConfig.kt        # Single server URL & STUN/TURN configuration
│       │   ├── model/GameModels.kt           # Typed state models & JSON parsers
│       │   ├── data/PreferencesRepository.kt # DataStore persistence (nickname, server URL, session token)
│       │   ├── audio/FeedbackManager.kt      # Synthesized sound effects & haptics
│       │   ├── network/ImposterSocketClient.kt # Socket.IO client, ack timeouts, time offset sync
│       │   ├── voice/WebRtcVoiceManager.kt   # WebRTC P2P audio mesh, audio routing, local mute, levels
│       │   ├── viewmodel/ImposterViewModel.kt # Unidirectional UI state & server-synced timers
│       │   └── ui/
│       │       ├── theme/                    # Obsidian dark theme + Space Grotesk / Plus Jakarta / JetBrains Mono
│       │       ├── components/CommonComponents.kt # Voice avatars, top HUD, voice bar, dialogs
│       │       └── screens/
│       │           ├── SplashScreen.kt
│       │           ├── HomeScreen.kt
│       │           ├── CreateRoomScreen.kt
│       │           ├── SettingsScreen.kt
│       │           ├── LobbyScreen.kt
│       │           ├── RoleAndTurnsScreens.kt
│       │           ├── DiscussionVoteScreens.kt
│       │           ├── ResultLeaderboardScreens.kt
│       │           └── GameRoomHost.kt
│       └── res/                              # Fonts, generated banner & adaptive launcher icon
└── server/                                   # Authoritative Node.js + Socket.IO backend
    ├── package.json
    ├── .env.example
    ├── src/
    │   ├── index.js                          # Express (/health, /public-rooms) + Socket.IO rate-limited server
    │   ├── roomManager.js                    # Authoritative state machine, scoring, timers, reconnects
    │   ├── wordService.js                    # Datamuse API fetcher (4s timeout, 30m cache, filtering)
    │   └── fallbackWords.js                  # 8 categories x 54 offline words
    └── test/
        └── server.test.js                    # Automated Node tests
```

---

## 2. Authoritative State Machine

```
  [LOBBY] ──(host startGame, >=3 connected players)──> [ROLE_REVEAL] (6s)
     ^                                                        │
     │                                               (timer expires)
     │                                                        v
     │                                                  [CLUE_TURNS] (per-player turn timer / doneTurn)
     │                                                        │
     │                                               (all turns finish)
     │                                                        v
     │                                                  [DISCUSSION] (discussion timer / all ready / host skip)
     │                                                        │
     │                                               (timer or skip)
     │                                                        v
     │                                                    [VOTING] (voting timer / all confirmed)
     │                                                     /     \
     │                     (imposter caught & connected)  /       \ (tie / zero votes / innocent ejected)
     │                                                   v         v
     │                                      [IMPOSTER_GUESS]       |
     │                                           (15s)             |
     │                                             \               /
     │                                              v             v
     │                                              [ROUND_RESULT] (9s or host nextRound)
     │                                               /           \
     │                        (round < totalRounds) /             \ (round == totalRounds)
     │                                             v               v
     │                                    [ROLE_REVEAL]       [MATCH_END] (Leaderboard)
     │                                                             │
     └──────────────────────────(host playAgain)───────────────────┘
```

---

## 3. Socket.IO Event Reference

All client requests support ack callbacks `{ ok: true, ... }` or `{ ok: false, error: "..." }`.

### Client -> Server
| Event | Payload | Description |
|---|---|---|
| `listPublicRooms` | `{}` | Fetch joinable/active public rooms |
| `createRoom` | `{ nickname, roomName, isPublic }` | Create room; returns `{ roomCode, playerId, playerToken, roomState }` |
| `joinRoom` | `{ roomCode, nickname }` | Join lobby; enforces unique nickname & 6-player max |
| `reconnectRoom` | `{ roomCode, playerId, playerToken }` | Reclaim seat within 30s grace window |
| `leaveRoom` | `{}` | Leave room; transfers host or deletes empty room |
| `toggleReady` | `{ ready? }` | Toggle lobby ready status |
| `updateSettings` | `{ imposterCount?, totalRounds?, category?, imposterClue?, clueTimeSec?, discussionTimeSec?, votingTimeSec? }` | Host-only lobby settings |
| `startGame` | `{}` | Host-only start (>=3 connected players) |
| `doneTurn` | `{}` | Active speaker ends turn early |
| `typedClue` | `{ clue }` | Optional 1-word typed clue by active speaker |
| `readyToVote` | `{ ready? }` | Mark ready to skip discussion |
| `skipToVoting` | `{}` | Host-only skip to voting |
| `submitVote` | `{ targetPlayerId, confirm }` | Select or lock secret vote (cannot vote for self) |
| `imposterGuess` | `{ guess }` | Caught imposter submits 1 final guess |
| `nextRound` | `{}` | Host-only advance from round result |
| `playAgain` | `{}` | Host-only reset scores & return to lobby |
| `setMicState` | `{ micOn }` | Request mic mute/unmute (server-enforced during `CLUE_TURNS`) |
| `webrtcOffer` / `webrtcAnswer` / `webrtcIce` | `{ toPlayerId, sdp / candidate }` | P2P WebRTC signaling relay |

### Server -> Client
- `roomState`: Sanitized broadcast state (**never** includes `secretWord`, `imposterIds`, `imposterClue`, or vote targets prior to reveal).
- `privateRole`: Sent **only** to each individual socket (`{ round, totalRounds, category, isImposter, secretWord, imposterClue }`).
- `phaseChange`, `turnStart`, `turnEnd`, `micPermissionUpdate`, `votingResult`, `roundResult`, `matchEnd`, `publicRoomsUpdated`, `settingsAdjusted`, `systemNotice`, `error`.

---

## 4. Exact Scoring Rules

- **Caught Imposter Exists** (single top-voted player is an imposter):
  - Caught imposter guesses secret word correctly (case-insensitive, ignoring punctuation/whitespace): **Imposters Win** -> each imposter `+3`, caught imposter `+1` extra (`+4` total).
  - Wrong or missed guess: **Crew Wins** -> each crew member `+2`; crew who voted for any imposter `+1` extra (`+3` total).
- **No Imposter Caught** (tie, zero votes, or innocent crew member ejected):
  - **Imposters Win** -> each imposter `+3`; if an innocent crew member was ejected, each imposter `+1` extra (`+4` total).
- **All Imposters Disconnect Mid-Round**: Round ends immediately, secret word & imposters revealed, `0` points awarded, game continues (or returns to lobby if `<3` connected players remain).

---

## 5. Server Setup & Free Hosting Guide

### Local Run & Tests
```bash
cd server
npm install
npm test        # Runs automated Node test suite
npm start       # Starts server on port 3000 (GET /health)
```

### Environment Variables (`server/.env`)
- `PORT` (default `3000`, provided automatically by cloud hosts)
- `CORS_ORIGIN` (default `*`)
- `WORD_FETCH_TIMEOUT_MS` (default `4000`)
- `WORD_CACHE_TTL_MS` (default `1800000` / 30 min)
- `RECONNECT_GRACE_MS` (default `30000` / 30 sec)

### Deploy Free on Render / Railway / Fly.io
- **Render**: Create a new **Web Service**, connect your repo, set Root Directory to `server`, Build Command `npm install`, Start Command `npm start`, Health Check Path `/health`.
- **Railway**: Create a project from repo, set Root Directory to `server`, Railway auto-detects `package.json` and runs `npm start`.
- **Fly.io**: Inside `server/`, run `fly launch` -> `fly deploy` (ensure WebSockets are enabled on port 3000 / 443).
- Update `ServerConfig.DEFAULT_SERVER_URL` in `app/src/main/java/com/example/config/ServerConfig.kt` (or edit Server URL in the app's Settings screen).
- **Strict NAT Note (TURN)**: Google's free STUN servers work on most Wi-Fi networks. For strict symmetric cellular NATs, configure a free/metered TURN server (`TURN_URL`, `TURN_USERNAME`, `TURN_CREDENTIAL`) in `ServerConfig.kt`.

---

## 6. Building the Android Release APK

- **Minimum SDK**: `24` (Android 7.0), **Target/Compile SDK**: `36`
- **Declared Permissions**: `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `WAKE_LOCK`, `VIBRATE`

### Build Commands
```bash
# Debug APK
./gradlew :app:assembleDebug

# Release APK (with release keystore environment variables)
export KEYSTORE_PATH=/path/to/your-release-key.jks
export STORE_PASSWORD=your_store_password
export KEY_PASSWORD=your_key_password
./gradlew :app:assembleRelease
```
Output APK path: `app/build/outputs/apk/release/app-release.apk` (or `debug/app-debug.apk`).

---

## 7. Multi-Device Testing & Test Checklist

Start the server (`cd server && npm start`) and point 3–6 Android devices (or emulators + physical phones) to the server URL via Settings.

| Check | Expected Result |
|---|---|
| Public vs Private rooms | Public rooms appear in `Public Rooms`; private rooms do not appear and are joinable only by 6-char code. |
| Capacity & min players | 7th player is rejected (`Room is full (6/6 players)`); host cannot start with fewer than 3 players. |
| Imposter bounds | Allowed imposters capped at `min(4, players - 2)`; higher counts disabled and auto-clamped if players leave. |
| Rounds 3–10 | Match runs for exact selected round count and ends with ranked Leaderboard (handling ties). |
| Word secrecy | Imposter `privateRole.secretWord` is `null`; `roomState` never includes `secretWord` or `imposterIds`. |
| Imposter clue ON/OFF | Clue ON sends identical hint without secret word to all imposters; Clue OFF shows only imposter banner/category. |
| Network words + fallback | Datamuse words fetched with 4s timeout & 30m cache; offline fallback (8x54 words) seamlessly supplies words if offline. |
| Voice rules | Only active speaker transmits during `CLUE_TURNS`; all players can toggle mic freely during `DISCUSSION` & `VOTING`. |
| Voting & scoring | Ties/zero votes eject nobody (`+3` imposters); innocent ejection gives imposters `+4`; caught imposter correct guess gives `+4`; crew catch gives `+2`/`+3`. |
| Reconnection | Dropping network restores player seat, role, timer, and WebRTC mesh within 30s grace window. |
| Play again | Host tapping `Play Again` returns same players to lobby with all scores/stats reset to 0. |
