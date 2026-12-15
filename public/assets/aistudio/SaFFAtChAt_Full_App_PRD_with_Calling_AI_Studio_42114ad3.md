# SaFFAtChAt — Full App PRD with Audio and Video Calling (for Google AI Studio)

Android (Kotlin, Jetpack Compose, Material 3) · Target: small friends group · v1 with calls · Dec 13, 2026

## 1. Summary

SaFFAtChAt is a private, WhatsApp-style messaging app for Android. Users sign in with phone OTP or Google, chat one-to-one or in groups, share media, and see read receipts and typing status in real time. This version adds full audio and video calling, both one-to-one (P2P) and group (up to 8 people), built on the Stream Video Android SDK.

This document is the complete build brief for AI-assisted code generation in Google AI Studio or Gemini. Build in the phase order in section 18, one phase at a time.

## 2. Goals and success metrics

- A new user signs in and sends a first message in under two minutes.
- A one-to-one call rings the other phone within 2 seconds on Wi-Fi.
- Call connect time under 4 seconds on Wi-Fi.
- Message delivery from send to display under 500 ms on Wi-Fi.
- Crash-free sessions above 99% in internal testing.
- Ten test users complete the full flow on their own phones without developer help.

## 3. Scope

### 3.1 In scope for v1

- Phone OTP and Google sign-in, profile setup and editing
- Chat list with search, filters, pin, mute, archive
- One-to-one and group text chat with real-time sync
- Image, video, and document sharing
- Read receipts, delivery status, typing indicator
- Reply, forward, copy, delete (for me and for everyone), reactions, star, pin message
- Group create, info, admin controls, invite link
- One-to-one audio and video calls (P2P)
- Group audio and video calls (up to 8 participants)
- Calls history, in-call controls, mini window, audio output selection
- Push notifications, incoming call notifications, quiet hours
- Privacy settings, block and report, app lock, screenshot block
- Light, dark, and system theme; English and Bangla
- Offline message queue and local cache
- Account deletion

### 3.2 Planned for v1.1

- Voice notes
- Scheduled messages, disappearing messages, view-once media
- Polls and group events
- Status and stories (24-hour updates)
- Link preview
- Backup and restore
- Chat lock and end-to-end encryption
- Screen sharing in calls

### 3.3 Later

- AI features with Gemini: smart reply, tone rewrite, grammar fix, image generation, moderation
- Live location
- QR contact add
- Multi-account and multi-device

### 3.4 Out of scope

- iOS and web clients
- Public channels at scale
- Payments

## 4. Users

- Primary user: a young adult on Android who uses WhatsApp daily and wants a private group of friends.
- Group admin: the friend who creates a group and manages members.
- Privacy-minded user: controls who sees last seen, photo, read receipts, and who can call them.

## 5. User flows

### 5.1 First-time sign-in

Splash, then Login (phone or Google), then OTP verify (phone only), then Profile setup (name required, photo optional), then Chat list with an empty state and a Start a chat button.

### 5.2 Send a message

Open a chat, type, tap send. The message shows a clock icon (sending), a single tick (sent), a double grey tick (delivered), and a double accent tick (read).

### 5.3 Start a one-to-one call

Open a chat, tap the video or audio icon in the top bar, or use the Calls history. Permission prompt appears the first time. Outgoing call screen shows Ringing. The other phone shows the incoming call screen. Accept connects; Decline ends with a missed call log on the caller side only if unanswered.

### 5.4 Start a group call

Open a group chat, tap the call icon, choose Audio or Video, select members (up to 7 others), tap Start. Members get an incoming group call notification and can join from it. Anyone can join while the call is active, up to 8 people.

### 5.5 Join or add during a call

In an active call, tap Add participant, select contacts, tap Add. Added people receive an incoming call prompt.

### 5.6 Switch audio to video

During an audio call, tap the Video button. The other side is asked to accept the camera switch. Declining keeps the call audio-only.

### 5.7 Send media

Chat, attachment button, Image, Video, or Document, select file, optional caption, send. Upload progress shows on the bubble.

### 5.8 Create a group

Chat list, new chat, New group, select members (2 or more), name and optional photo, Create.

### 5.9 Manage privacy

Profile, Settings, Privacy. Change last seen, profile photo, about, read receipts, online status, who can call me, who can add me to groups. Changes save immediately.

### 5.10 Block a user

Chat info, Block, confirm. A blocked user cannot message, call, or see last seen. Unblock from Settings, Blocked users.

### 5.11 Delete account

Settings, Delete account, type DELETE to confirm. The account and profile are deleted and messages sent by the user are removed for others within 7 days. The app signs out immediately.

## 6. Navigation

### 6.1 Bottom navigation

Three tabs: Chats, Groups, Profile. The Calls history is a filter chip inside the Chats tab. Status is hidden in v1.

### 6.2 Screen map

1. Splash
2. Login
3. OTP verification
4. Profile setup
5. Chat list (Chats tab, Groups tab, Calls filter)
6. Chat screen
7. Message info sheet
8. Forward picker
9. New chat
10. New group
11. Group info
12. Media gallery
13. In-chat search
14. Outgoing call
15. Incoming call (full screen)
16. Active audio call
17. Active video call
18. Active group call (audio or video)
19. Participant grid
20. Call info sheet
21. Add participants sheet
22. Call ended summary
23. Audio output picker
24. Profile
25. Edit profile
26. Settings
27. Privacy
28. Notifications
29. Storage and data
30. Blocked users
31. Appearance
32. Help and feedback
33. Delete account

### 6.3 Deep links

- Notification tap opens the target chat.
- Call notification tap opens the incoming call screen or the active call.
- Invite link saffatchat://join/{code} opens a group join preview.

## 7. Functional requirements

### 7.1 Authentication (FR-AUTH)

- FR-AUTH-01: Phone login with country code picker and libphonenumber validation. Continue disabled until valid.
- FR-AUTH-02: Send OTP through Firebase Auth with a 60-second resend countdown.
- FR-AUTH-03: Six OTP boxes with auto-advance, paste, and auto-read where supported.
- FR-AUTH-04: Google sign-in through Credential Manager with Firebase.
- FR-AUTH-05: First login creates users/{uid} and opens profile setup.
- FR-AUTH-06: Session persists across restarts. Logout clears the FCM token, the Stream session, and local Room data.
- FR-AUTH-07: Account deletion removes the Auth user, user document, and Stream user, and marks messages as deleted for others.

### 7.2 Profile (FR-PROF)

- FR-PROF-01: Name required (2 to 40 characters). Bio optional (up to 139 characters).
- FR-PROF-02: Photo from camera or gallery, cropped to a circle, resized to 512 px, uploaded to Storage.
- FR-PROF-03: Phone number is read-only.
- FR-PROF-04: Optional unique username (3 to 20 letters, digits, underscore).
- FR-PROF-05: QR code of the user's profile link.

### 7.3 Contacts (FR-CONT)

- FR-CONT-01: Contact list shows phone contacts who use the app, matched by phone number hash. Read contacts only after an explanation and permission.
- FR-CONT-02: Search by name, username, or phone number.
- FR-CONT-03: Blocked users never appear in search.

### 7.4 Chat list (FR-LIST)

- FR-LIST-01: Pinned chats first, then by last message time.
- FR-LIST-02: Row shows avatar, name, preview (text or Photo, Video, Document, Call label), time, unread badge, mute and pin icons.
- FR-LIST-03: Filter chips: All, Unread, Groups, Calls. Instant and local.
- FR-LIST-04: Swipe left archives. Swipe right toggles mute. Long press opens a menu.
- FR-LIST-05: Draft text appears as Draft: in accent colour.
- FR-LIST-06: Archived chats sit in their own section. A new message unarchives the chat.
- FR-LIST-07: Search results grouped as Chats and Contacts.
- FR-LIST-08: Pull to refresh re-syncs.
- FR-LIST-09: Maximum three pinned chats.

### 7.5 Messaging (FR-MSG)

- FR-MSG-01: Text up to 4,000 characters. Input grows to five lines.
- FR-MSG-02: Send is disabled for empty or whitespace-only text.
- FR-MSG-03: Optimistic send with a clock icon. Failed sends show a red icon; tap to retry.
- FR-MSG-04: Offline messages queue in Room and send in order on reconnect.
- FR-MSG-05: Firestore snapshot listener for the open chat. 30 messages per page, older pages on scroll up.
- FR-MSG-06: Read status stored per recipient. In groups, double accent tick only when all recipients have read. Turning off read receipts also hides others' receipts.
- FR-MSG-07: Delivered is set when the recipient device receives the message.
- FR-MSG-08: Typing indicator writes typing/{uid} with a 5-second timeout. Group shows Name is typing.
- FR-MSG-09: Reply shows a quoted block. Tapping the quote jumps to the original.
- FR-MSG-10: Forward opens a chat picker. Forwarded label shown.
- FR-MSG-11: Copy to clipboard with a toast.
- FR-MSG-12: Delete for me hides locally. Delete for everyone allowed within 60 minutes; content becomes This message was deleted.
- FR-MSG-13: Reactions: press and hold shows six emojis. One reaction per user per message.
- FR-MSG-14: Edit within 15 minutes with an Edited label (optional in v1).
- FR-MSG-15: Star saves to Starred in chat info.
- FR-MSG-16: Pin one message per chat, shown as a banner.
- FR-MSG-17: Message info sheet shows Sent, Delivered, Read times per participant.
- FR-MSG-18: Date dividers: Today, Yesterday, or the date.
- FR-MSG-19: Auto-scroll on send and on incoming messages when at the bottom. Otherwise show a New messages pill with count.
- FR-MSG-20: In-chat search highlights and moves between matches.
- FR-MSG-21: Room keeps 1,000 messages per chat; older ones load on demand.
- FR-MSG-22: Call events appear in the chat as system messages: Call started, Missed call, Call ended with duration.

### 7.6 Media (FR-MEDIA)

- FR-MEDIA-01: Images resized to 1600 px long side, 80% JPEG, before upload.
- FR-MEDIA-02: Videos up to 64 MB and 3 minutes.
- FR-MEDIA-03: Documents up to 50 MB: PDF, DOC, DOCX, XLS, XLSX, PPT, PPTX, TXT, ZIP.
- FR-MEDIA-04: Upload ring over the thumbnail. Cancel removes the message.
- FR-MEDIA-05: Storage path chats/{chatId}/{messageId}/. Coil caches thumbnails.
- FR-MEDIA-06: Viewer with pinch zoom, swipe between images, save, share.
- FR-MEDIA-07: Gallery per chat with tabs: Media, Links, Docs.
- FR-MEDIA-08: Crop and caption before sending.
- FR-MEDIA-09: Data saver: compressed images only, no auto video download.

### 7.7 Groups (FR-GRP)

- FR-GRP-01: Name 1 to 50 characters, optional photo, optional description up to 300. Maximum 50 members for chat.
- FR-GRP-02: Creator is admin. Admins add or remove members, edit info, and promote others.
- FR-GRP-03: Admins choose whether everyone or only admins can edit info and send messages.
- FR-GRP-04: Invite link per group. Admins can disable it. Joining shows a preview.
- FR-GRP-05: Leaving removes the user. If the last admin leaves, the oldest member becomes admin.
- FR-GRP-06: System messages for created, added, removed, left, renamed.
- FR-GRP-07: Group info lists members with admin badges; long press for admin actions.

### 7.8 Calling (FR-CALL)

Calls use the Stream Video Android SDK for signalling, media, ringing, and group call management. Stream is the provider of record for call media; the app does not run its own media server.

- FR-CALL-01: Call types: one-to-one audio, one-to-one video, group audio, group video. Maximum 8 participants per call in v1.
- FR-CALL-02: Starting a call requires camera permission for video and microphone permission for both types. Show the permission screen with reasons before the first request. If denied twice, offer Open settings.
- FR-CALL-03: Starting a call creates a Stream call with the chat ID as the call ID. Ringing goes to all invited members. A call not answered in 45 seconds ends and logs a missed call for the caller.
- FR-CALL-04: Incoming call shows full screen when the app is open, and a full-screen intent notification when locked or in background. Accept, Decline, and quick reply (Call you later, Busy now, In a meeting) are available. Quick replies send a text message to the caller.
- FR-CALL-05: Accepting joins the call. Decline notifies the caller. For group calls, declining does not end the call for others.
- FR-CALL-06: In-call controls: mute microphone, camera on or off, flip camera, speaker or earpiece or Bluetooth or wired output, add participant (during any call, up to 8), switch audio to video (with the other side's consent), end call.
- FR-CALL-07: One-to-one end call ends for both sides. Group call end by one person leaves the others connected. Only admins can end a group call for everyone; a long press of 1 second confirms.
- FR-CALL-08: Active speaker is highlighted. Participant tiles show mic and camera state.
- FR-CALL-09: Video layouts: 2 people full screen with local preview; 3 to 4 in a 2 by 2 grid; 5 to 8 in a grid with a thumbnail strip. Tap to pin a tile.
- FR-CALL-10: Picture-in-picture: leaving the call screen shows a floating window. Tap to return. Drag to any corner. Long press to end.
- FR-CALL-11: Network quality is shown in the top bar. Poor quality opens a sheet with bitrate, latency, and packet loss in plain labels.
- FR-CALL-12: Reconnect: a yellow banner while reconnecting. If it fails for 30 seconds, show Call dropped with Retry.
- FR-CALL-13: Calls history lists incoming, outgoing, and missed calls with duration and a call-back button. Long press deletes the entry for the user only.
- FR-CALL-14: Call ended summary shows type, duration, participants, and time. Buttons: Call again, Message, Close.
- FR-CALL-15: Audio output picker lists phone speaker, earpiece, Bluetooth device names, and wired headset.
- FR-CALL-16: Calls are blocked for blocked users in both directions. Blocked users cannot ring the blocker.
- FR-CALL-17: Who can call me: everyone, contacts, or nobody. Applies to one-to-one calls. Group calls follow group membership.
- FR-CALL-18: Only one active call per user. Starting or accepting another call prompts the user to end the current call first.
- FR-CALL-19: Call metadata (who called whom, time, type, duration) is stored in calls/{callId}. Media is never stored by the app.
- FR-CALL-20: Do Not Disturb (quiet hours) silences the ringtone and vibration for incoming calls, but full screen still appears for calls marked urgent by repeat callers within 3 minutes.
- FR-CALL-21: Calls do not run as a foreground service in v1 beyond the active call session provided by the SDK. The app must declare the required foreground service types for camera and microphone when the call is active.

### 7.9 Notifications (FR-NOTIF)

- FR-NOTIF-01: FCM for new messages, group mentions, added-to-group, and incoming calls (high priority data message).
- FR-NOTIF-02: Notification shows sender, group name for groups, and preview or Photo, Video, Document, or Call.
- FR-NOTIF-03: Lock screen preview can be turned off.
- FR-NOTIF-04: Quiet hours mute sound and vibration except for urgent calls (FR-CALL-20).
- FR-NOTIF-05: Per-chat mute: 8 hours, 1 week, or always.
- FR-NOTIF-06: Message notification actions: inline Reply and Mark as read.
- FR-NOTIF-07: Tapping opens the target chat or call screen.
- FR-NOTIF-08: Channels: Messages, Groups, Calls, Other.

### 7.10 Privacy and security (FR-PRIV)

- FR-PRIV-01: Last seen and online status: everyone, contacts, or nobody.
- FR-PRIV-02: Profile photo and about: everyone, contacts, or nobody.
- FR-PRIV-03: Who can add me to groups: everyone, contacts, or nobody.
- FR-PRIV-04: Read receipts toggle. When off, the user also cannot see others' receipts.
- FR-PRIV-05: Blocking hides last seen and profile photo, stops messages and calls both ways, and mutes notifications from the blocked user.
- FR-PRIV-06: Report includes a reason, optional text, and the last 5 messages. Stored in reports/{id} for review.
- FR-PRIV-07: App lock by fingerprint, face unlock, or 4-digit PIN. Auto-lock after 1, 5, or 15 minutes in the background.
- FR-PRIV-08: Screenshot block sets FLAG\_SECURE on chat and call screens.
- FR-PRIV-09: Messages and calls from non-contacts go to a Requests folder until accepted.
- FR-PRIV-10: End-to-end encryption is v1.1. In v1, data is encrypted in transit and at rest. The UI must not claim end-to-end encryption in v1.
- FR-PRIV-11: Calls use encrypted media transport provided by the SDK. Do not describe calls as end-to-end encrypted in v1 UI copy.

### 7.11 Settings and appearance (FR-SET)

- FR-SET-01: Theme: system (default), light, dark. Applies immediately.
- FR-SET-02: Language: English or Bangla. Applies immediately.
- FR-SET-03: Font size: small, medium, large, extra large.
- FR-SET-04: Wallpaper: default pattern, solid colour, or custom image; global or per chat.
- FR-SET-05: Theme colour: teal default, plus six accents.
- FR-SET-06: Storage: media size, clear cache, monthly data usage (including call data where the SDK reports it).
- FR-SET-07: Help: FAQ, feedback form to feedback/{id}, app version, open source licences.
- FR-SET-08: Log out and Delete account at the bottom, clearly separated.

### 7.12 Stability and analytics (FR-OPS)

- FR-OPS-01: Crashlytics for crashes and non-fatal errors.
- FR-OPS-02: Analytics events: sign\_up, first\_message, group\_created, media\_sent, call\_started, call\_accepted, call\_ended (type and duration only), privacy\_changed. Never log message text or call content.
- FR-OPS-03: Feedback form records app version and device model.

## 8. Data model

### 8.1 Firestore

```
users/{uid}
  name, username, phoneHash, photoUrl, bio
  lastSeen, online, fcmToken, createdAt
  privacy: { lastSeen, photo, about, addToGroups, readReceipts, onlineStatus, whoCanCall }
  blocked: [uid]

chats/{chatId}
  type: direct | group
  participants: [uid]
  admins: [uid]
  name, description, photoUrl, inviteCode
  permissions: { editInfo, sendMessages }
  lastMessage: { text, type, senderId, createdAt }
  activeCallId: string (nullable)
  pinnedMessageId, updatedAt

chats/{chatId}/messages/{messageId}
  senderId, type: text | image | video | document | system | call
  text, mediaUrl, mediaName, mediaSize, thumbnailUrl
  replyTo, forwarded, edited
  reactions: { uid: emoji }
  status: { uid: { delivered, read } }
  deletedFor: [uid], deletedForAll
  callId (for call events), createdAt

chats/{chatId}/typing/{uid}
  isTyping, updatedAt

calls/{callId}
  chatId, type: audio | video, isGroup
  initiatorId, participants: [uid]
  startedAt, answeredAt, endedAt, durationSec
  status: ringing | active | ended | missed | declined
  participantStates: { uid: { joinedAt, leftAt, declined } }

callHistory/{uid}/entries/{callId}
  callId, chatId, direction: incoming | outgoing | missed, type, durationSec, createdAt, hidden

reports/{reportId}
feedback/{id}
```

Stream holds the live call media and participant state. The calls collection is the app's own record for history and call messages.

### 8.2 Local Room tables

- messages (with pendingSend flag)
- chats (chat list summary)
- users (contact cache)
- drafts (chatId, text)
- callHistory (mirror for offline viewing)

### 8.3 Indexes

- chats where participants array-contains uid, by updatedAt descending
- messages by createdAt descending
- callHistory by createdAt descending

## 9. Security rules (summary)

- Users read and write only their own users/{uid}. Public fields (name, photoUrl, username, bio) are readable by signed-in users.
- Chats and messages readable only by participants. Only participants create messages.
- Only the sender deletes a message for everyone, within 60 minutes.
- Group admin fields change only by admins.
- Calls: only participants of a chat can create or join a call for that chat. Blocked users cannot create or join calls with the blocker.
- callHistory/{uid} readable only by that uid.
- Storage: only chat participants read media in their folder. Upload limit 64 MB.
- Phone numbers are never stored in client-readable fields; use phoneHash.
- Stream tokens are issued by a server function after Firebase Auth verification. Never embed the Stream secret in the app.

## 10. Non-functional requirements

- Chat list opens under 1 second with 100 chats cached.
- Call screens render at 60 fps on a mid-range phone with 4 video tiles.
- Battery: no always-on foreground service outside active calls. Background updates come through FCM.
- Offline: cached chats, messages, and call history open with no network.
- Cache limit 500 MB, configurable.
- Accessibility: TalkBack labels on all controls; 48 dp touch targets; text scales to 200%; colour is never the only signal.
- Localization: values/strings.xml (English) and values-bn/strings.xml (Bangla).
- Compatibility: Android 8.0 (API 26) and above. Target the latest stable API. Camera and microphone permissions declared in the manifest.
- Logging: no personal data, message text, or call content in logs.
- Privacy policy and terms linked from Login and Settings.

## 11. Design system

### 11.1 Colours

| Token | Light | Dark |
| --- | --- | --- |
| Primary (top bar) | #075E54 | #1F2C34 |
| Accent (send, unread, read tick, call accept) | #25D366 | #00A884 |
| Outgoing bubble | #DCF8C6 | #005C4B |
| Incoming bubble | #FFFFFF | #202C33 |
| Chat background | #ECE5DD | #0B141A |
| Text primary | #111B21 | #E9EDEF |
| Text secondary | #667781 | #8696A0 |
| Error and decline or end call | #D93025 | #F28B82 |
| Call screen background | #0B3D38 | #0B141A |
| Reconnect banner | #F9AB00 | #F9AB00 |

Body text contrast at least 4.5:1.

### 11.2 Typography

- Latin: Roboto. Bangla: Noto Sans Bengali.
- Screen title 20sp Medium. Contact name 16sp SemiBold. Message 15sp. Meta 11sp. Button 14sp Medium.
- Call contact name 22sp Medium. Call duration 16sp tabular. Control labels 12sp.
- Follows the font size setting and system scale up to 200%.

### 11.3 Shape and spacing

- Bubble radius 12 dp, sender corner 4 dp.
- Cards and sheets 16 dp. Buttons pill-shaped.
- Base spacing 4 dp. Screen margin 16 dp.
- Touch target 48 dp minimum. Accept and Decline buttons 72 dp on incoming call.

### 11.4 Motion

- New message: fade and slide up, 200 ms.
- Button press: scale to 0.96, 100 ms.
- Screen transitions: shared axis horizontal, 300 ms.
- Pulsing ring while connecting or ringing.
- Reduced motion setting turns off non-essential motion.

### 11.5 Core components

Message bubble (text, media, document, system, call event, deleted), reply quote, forwarded label, reaction chip, read tick (clock, single, double grey, double accent), date divider, chat row, search bar, filter chip, bottom navigation, top bar, composer, typing indicator, unread badge, empty state, shimmer, context menu, reaction picker, bottom sheet, snackbar with undo.

Call components: call control bar (five buttons), participant tile with name and state, active speaker border, local preview tile, network indicator, reconnect banner, incoming call action buttons, mini window, call history row.

### 11.6 Key screens

- Login: centred logo, phone field with country code, Continue, Google button, terms link.
- Chat list: app bar with search and menu, filter chips, rows, floating new-chat button.
- Chat: top bar with back, avatar, name, subtitle, audio and video call icons; message list; composer.
- Incoming call: full screen blurred photo, name, call type label, Decline and Accept at the bottom, quick reply link above.
- Active video call: full-screen remote video, draggable local preview, control bar at the bottom.
- Active group call: participant grid with names and active speaker border.
- Profile: avatar, name, bio, phone, QR code, Settings list, Log out.

## 12. Interaction rules

- Destructive actions always ask first. Delete and archive offer 5-second undo.
- Failed actions show a snackbar with retry.
- Empty states include one clear next action.
- Shimmer for lists; small progress indicator for actions.
- Keyboard never hides the composer.
- System back closes sheets and menus before leaving a screen.
- Long press a message for the context menu.
- Video call controls auto-hide after 3 seconds; tap the screen to show.
- Single tap End call on a one-to-one call, with 3-second undo. Long press 1 second for group calls.
- Do not end calls on device shake.

## 13. Error handling

- No network: banner "You are offline. Messages will send when connected." Composer still works.
- Call fails to connect: show Could not connect with Retry and Message options.
- Camera or microphone blocked: explain and link to settings.
- Invalid OTP: inline error, field clears.
- Expired OTP: Resend code.
- Upload failed: retry icon on bubble.
- Server error: generic message with retry; log without personal data.

## 14. Notification copy

- New message: title = sender; body = text or Photo.
- Group message: title = group; body = Sender: text.
- Incoming call: title = caller name; body = Audio call or Video call; actions Accept and Decline.
- Missed call: title = Missed call; body = from caller name.
- Added to group: You were added to {group}.

## 15. Localization

- Every string has a key. English is the source. Bangla for all v1 strings.
- Dates and times follow the device locale; Bangla digits are an option.
- Layouts allow 30 percent text growth without clipping.

## 16. Testing

### 16.1 Unit tests

- ViewModel state for chat list, send, read status, and call state.
- Repository tests with fake Firestore and fake call service.
- Validation for phone, name, username, group name.
- Missed call rules: 45-second timeout and decline handling.

### 16.2 UI tests

- Login to chat list.
- Send a message and see status change.
- Create a group.
- Start, accept, and end a one-to-one call with a second test account.
- Privacy toggle persists after restart.

### 16.3 Manual test matrix

- Two phones: Android 8 or 9, and Android 13 or newer.
- Call on Wi-Fi, then mobile data, then airplane mode and back.
- Locked phone receives an incoming call full screen.
- Group call with 3 and with 8 people.
- Audio to video switch with consent and with decline.
- Bluetooth headset switches output mid-call.
- Dark mode and Bangla on every screen.
- TalkBack pass on Login, Chat list, Chat, and Incoming call.

### 16.4 Release criteria

- No crash in a 20-minute chat session and a 15-minute group video call on two devices.
- Every Must feature in section 18 passes manual test.
- Privacy policy linked and accurate, including call data handling.

## 17. Stream integration notes

- Install the Stream Video Android SDK and follow its setup for Compose.
- Create a Stream app; keep the API key in the app and the secret only on the server.
- A server function (Firebase Cloud Functions) mints a Stream user token after verifying the Firebase Auth ID token.
- Map each chat ID to a Stream call ID so the chat and call stay linked.
- Use the SDK ringing flow for one-to-one and group calls; use the SDK participant list for the grid.
- Write call start, answer, end, and duration to calls/{callId} from the client or a function, and mirror entries to callHistory/{uid}.
- Check current Stream pricing and limits in the Stream dashboard before launch. Do not hard-code limits from this document.

## 18. Build plan

### Phase 1 (weeks 1 to 2): foundation

1. Project setup, theme, Navigation Compose, Room, dependency injection
2. Login with phone OTP and Google, profile setup
3. Chat list UI with sample data

### Phase 2 (weeks 3 to 4): core messaging

4. Firestore chat and message repository
5. Chat screen: send, receive, bubbles, timestamps, dividers
6. Read receipts, delivery status, typing indicator
7. Offline queue

### Phase 3 (week 5): groups and media

8. Create group, group info, admin controls, invite link
9. Image, video, and document sharing; media viewer; gallery
10. Reply, forward, copy, delete, reactions, star, pin

### Phase 4 (weeks 6 to 7): calling

11. Stream setup, token function, permissions screen
12. One-to-one audio call: outgoing, incoming, active, end
13. One-to-one video call with local preview and controls
14. Group audio and video call: grid, active speaker, add participants
15. Mini window, audio output picker, call info sheet, reconnect banner
16. Calls history, missed call logic, call event messages in chat
17. Incoming call notifications and quick replies

### Phase 5 (week 8): settings, privacy, notifications

18. Settings, privacy (including who can call me), theme, language, font size
19. Push notifications with FCM, quiet hours, mute
20. Block (including calls), report, app lock, screenshot block
21. Account deletion (including Stream user)

### Phase 6 (week 9): polish and release

22. Accessibility, animations, empty and loading states
23. Crashlytics, Analytics, feedback form
24. Test matrix, Play Console internal testing, bug fixes

### Priority labels

- Must: Phases 1 to 5, all of section 3.1 including calling
- Should: section 3.2
- Could: section 3.3

## 19. Risks

| Risk | Impact | Mitigation |
| --- | --- | --- |
| Call cost grows with usage | High | Check Stream pricing before launch; limit group size to 8; show usage in Settings |
| Battery drain during calls | Medium | Use SDK defaults; end calls cleanly; test on mid-range phones |
| Firestore read cost | High | Paginate, cache in Room, listen only to open chats |
| AI-generated code bugs | Medium | Build one phase at a time, test after each, paste errors back |
| Wrong privacy claims | High | Do not claim end-to-end encryption in v1 |
| Scope creep | High | Keep the Must list fixed; new ideas go to v1.1 |

## 20. Open questions

1. Confirm Stream Video or switch to Agora before Phase 4 begins.
2. Is the group chat limit 50 members, and the group call limit 8?
3. Should Bangla or English be the default language?
4. Who owns the Firebase, Stream, and Play Console accounts?
5. Is Gemini API key developer-owned or user-owned?

## 21. Using this PRD with Google AI Studio

Attach sections 7 (functional requirements), 8 (data model), 11 (design system), and 18 (build plan) as context. Ask the model to build one phase at a time: file tree first, then full code per file with comments, then Gradle dependencies, then a short test checklist for that phase. Never request all phases in one prompt. For calling, paste section 17 as well.
