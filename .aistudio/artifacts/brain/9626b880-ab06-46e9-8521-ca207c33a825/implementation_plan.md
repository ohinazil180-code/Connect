# SaFFAtChAt Feature Expansion: Quick Dark Mode, AI File & Chat Assistant, and Real-Time Calling Sync

Add instant Light/Dark theme switching from the Home bar and Profile screen, an AI Assistant powered by Firebase AI Logic that reads attached images, documents, and chat threads, and full bidirectional Firestore + Stream Video real-time call state synchronization.

## User Review & Critical Decisions

> [!IMPORTANT]
> All four product choices confirmed during clarification are locked into this plan. One security/backend provisioning step (`ai_logic` via `ProvisionFirebase`) will run automatically during implementation using your existing Firebase project.

- **Confirmed Decision 1 — Quick Dark Mode Toggle**: Place an instant Sun/Moon icon button in the Home top app bar and a dedicated Light/Dark `Switch` row on the Profile screen, keeping Appearance settings in sync.
- **Confirmed Decision 2 — AI Assistant for Files & Messages**: Add a dedicated **AI Chat** destination (accessible from the Home navigation bar/rail) supporting text, images, and document files, plus a **"Summarize with AI"** action inside any 1:1 or group chat thread.
- **Confirmed Decision 3 — Real-Time Audio & Video Calling**: Combine live per-call Firestore document listeners (for instant caller/callee state transitions on ring, accept, decline, and hang-up) with Stream Video SDK WebRTC media streams.
- **Confirmed Decision 4 — Real-Time Sync & Sign-In**: Retain real-time Cloud Firestore `.snapshots()` listeners across all messaging/calling streams and Google Sign-In via Jetpack Credential Manager.

---

## 1. Overview & Core Concept

- **What It Does**:
  1. **One-Tap Dark Mode**: Users can flip between Light and Dark themes anywhere on the Home shell or Profile tab without navigating deep into Settings.
  2. **Multimodal AI Chat & Thread Summarizer**: Users can open a dedicated AI Assistant conversation to ask questions, attach photos or documents (PDF/text/files) for analysis, or tap "Summarize chat" inside any friend or group conversation to get a streamed recap of recent messages.
  3. **Bidirectional Real-Time Call Signaling**: Both caller and callee listen directly to the live `calls/{callId}` document alongside Stream Video SDK sessions so ringing, acceptance, decline, participant additions, and hang-ups synchronize immediately across devices.
- **Target Audience**: Private friend groups already using SaFFAtChAt who want effortless theme comfort, built-in AI help for shared files and busy group threads, and responsive audio/video calls.
- **Key Value**: Cuts theme-switching friction to one tap, brings Gemini multimodal reasoning directly onto user-shared images/docs/chats with zero external API keys, and eliminates stale call states between caller and callee.

---

## 2. User Experience & Visual Design

- **Key User Flows**:
  1. **Dark Mode Toggle Flow**:
     - On **Home**, tapping the Moon/Sun icon in the top app bar resolves the currently displayed brightness (treating `System` according to OS night mode) and persists the opposite `Light` or `Dark` preference immediately.
     - On **Profile**, toggling the **Dark mode** switch updates the exact same preference store so every screen, chat wallpaper overlay, and bubble palette adapts seamlessly without restarting.
  2. **AI Chat & File Analysis Flow**:
     - User taps the **AI** tab in the bottom navigation bar (or side navigation rail on tablets) to open the AI Assistant conversation.
     - User types a prompt and optionally attaches an **Image** (via Android Photo Picker, compressed safely below 20 MB) or **Document/File** (via system document picker, reading text/PDF bytes within inline limits).
     - Pressing Send streams the AI response token-by-token into an incoming assistant bubble with clear loading, streaming, and actionable error states.
     - Inside any 1:1 or group **Chat Screen**, opening the top-bar menu or tapping the **Summarize** action sends the recent non-deleted thread messages to the AI Assistant and displays a streamed summary sheet with one-tap "Copy" or "Continue in AI Chat" actions.
  3. **Real-Time Call Synchronization Flow**:
     - Caller initiates an audio or video call -> Firestore creates `calls/{callId}` (`ringing`) and Stream Video opens the room -> Caller subscribes to `calls/{callId}` snapshots.
     - Callee receives the live incoming call screen -> Accepting updates `calls/{callId}` to `active` and joins the Stream Video room -> Caller immediately transitions from `Ringing` to `Active` and starts the synchronized timer.
     - Declining or ending on either side updates `calls/{callId}` (`declined` / `ended`), immediately closing the other participant's call screen, logging call history, and posting the call event bubble in chat.

- **Visual Identity & Theme**:
  - *Aesthetic Direction*: Crisp WhatsApp-inspired Material 3 surfaces pairing deep teal top bars (`#075E54` light / `#1F2C34` dark) and signal green accents (`#25D366` / `#00A884`) with distinct AI Assistant sparkle accents using existing `MaterialTheme.colorScheme` tokens.
  - *Typography & Layout*: Retains bundled `Roboto` and `Noto Sans Bengali` scales, 48dp minimum touch targets, edge-to-edge `Scaffold` insets, and adaptive `NavigationRail` on screens `>= 600dp` wide.
- **Interactive Feedback & Motion**:
  - Smooth animated theme transitions, streaming token indicator while Gemini responds, quick retry button on transient AI timeouts/errors, and non-blocking snackbars for missing Stream credentials or offline states.

---

## 3. Key Product Decisions & Trade-Offs

- **Decision 1: Firebase AI Logic (`Firebase.ai`) + App Check vs. Client API Key**
  - *Chosen Approach*: Provision `ai_logic` via `ProvisionFirebase`, wire `configureAppCheck(this, intent)` in `MainActivity.onCreate()`, and route all AI chat, file analysis, and thread summarization through `gemini-4-hydrogen` (`ThinkingLevel.LOW`) with automatic split-timeout failover (`25s` primary -> `35s` fallback) to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).
  - *Why*: Eliminates hardcoded or `.env` Gemini keys, protects backend quota via App Check attestation, and streams responses cleanly even under transient load.
  - *Alternatives Considered*: Direct REST calls with a client API key — rejected because Firebase AI Logic is the standard zero-key Android integration in this environment.

- **Decision 2: Local Room Persistence for AI Chat History**
  - *Chosen Approach*: Store the user's AI Assistant conversation turns and attachment metadata locally in Room (`ai_messages`) while streaming responses live from `Firebase.ai`.
  - *Why*: Gives instant offline reading of past AI answers and attachment prompts without altering shared peer-to-peer Firestore chat schemas.
  - *Alternatives Considered*: Ephemeral in-memory chat only — rejected because users expect their AI conversations to persist across app restarts.

- **Decision 3: Live Per-Call Firestore Document Listener + Stream Video SDK**
  - *Chosen Approach*: Attach a dedicated `observeCallRecord(callId)` snapshot listener whenever a call is `OUTGOING_RINGING`, `INCOMING_RINGING`, or `ACTIVE`, paired with Stream Video SDK `Call` lifecycle hooks (`create`, `ring`, `join`, `leave`).
  - *Why*: Fixes asymmetric hang-up/accept races where one side only polled the list query, ensuring instant bidirectional state updates even if the remote peer declines or drops.

---

## 4. Technical Architecture & Data Strategy *(Technical Reference)*

- **Architecture & Component Diagram**:
```text
┌─────────────────────────────────────────────────────────────────────────┐
│ MainActivity (configureAppCheck BEFORE setContent + Dynamic Theme/Locale)│
└───────────────────────────────┬─────────────────────────────────────────┘
                                │
        ┌───────────────────────┼───────────────────────┐
        ▼                       ▼                       ▼
┌───────────────┐       ┌───────────────┐       ┌────────────────┐
│ HomeShell &   │       │ ChatScreen &  │       │ CallingScreens │
│ ProfileScreen │       │ AiChatScreen  │       │ + PiP Overlay  │
│ (Dark Toggle) │       │ (Files/Recap) │       │                │
└───────┬───────┘       └───────┬───────┘       └────────┬───────┘
        │                       │                        │
        ▼                       ▼                        ▼
┌───────────────┐       ┌───────────────┐       ┌────────────────┐
│ Preferences   │       │ AiChatVM ->   │       │ CallVM ->      │
│ DataStore     │       │ AiRepository  │       │ CallRepository │
│ (Light/Dark)  │       │ (Firebase.ai) │       │ (Firestore +   │
└───────────────┘       └───────┬───────┘       │  Stream Video) │
                                │               └────────┬───────┘
                                ▼                        ▼
                        ┌───────────────┐       ┌────────────────┐
                        │ Room Cache    │       │ Firestore DB   │
                        │ (ai_messages) │       │ calls/{callId} │
                        └───────────────┘       └────────────────┘
```

- **Data Model & State**:
  - `UserPreferences`: Existing `themeMode` (`SYSTEM`, `LIGHT`, `DARK`) drives both the Home top-bar toggle and Profile switch, resolving `SYSTEM` against the OS dark theme state when toggling.
  - `AiMessageEntity` (Room): `id`, `uid`, `role` (`user` / `model`), `text`, `attachmentUri`, `attachmentName`, `attachmentMimeType`, `createdAtMillis`.
  - `CallRecord` (Firestore `calls/{callId}`): Existing real-time fields (`status`, `initiatorId`, `participants`, `callType`, `durationSec`, `answeredAt`, `endedAt`) watched directly by document snapshot during active/ringing phases.

- **Interactive Component & State Mapping**:
  - *Home Top Bar Dark Toggle & Profile Switch*: Computes `effectiveDark = when(themeMode) { DARK -> true; LIGHT -> false; SYSTEM -> isSystemInDarkTheme() }` and invokes `sessionVm.setThemeMode(if (effectiveDark) AppThemeMode.LIGHT else AppThemeMode.DARK)`.
  - *AI Chat Screen (`AiChatScreen`)*: Manages text composer, Photo Picker (image resized <= 1600px) and Document Picker (`OpenDocument` reading inline `ByteArray` / UTF-8 text under 20 MB), streams chunks via `chat.sendMessageStream(...)` into `UiState.Streaming`, persists completed turns to Room, and exposes "Clear chat" + "Retry" on errors.
  - *In-Thread AI Summary Sheet (`ChatScreen`)*: Extracts up to the latest 40 visible thread messages, formats speaker + timestamp lines, and streams a concise bulleted summary via `AiRepository.summarizeThread(...)`.
  - *Real-Time Call Observer (`CallViewModel`)*: Starts `observeCallRecord(callId)` upon launching or accepting a call; reacts immediately when remote `status` shifts to `ACTIVE`, `DECLINED`, `MISSED`, or `ENDED`, tearing down Stream Video tracks cleanly and navigating to `CallEndedSummaryScreen`.
