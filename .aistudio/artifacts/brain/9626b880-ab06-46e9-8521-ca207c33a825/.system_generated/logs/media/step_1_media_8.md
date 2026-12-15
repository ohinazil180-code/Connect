# SaFFAtChAt — Calling UI Design PRD (for Google Stitch)

Android (Kotlin, Jetpack Compose, Material 3) · Audio and video calls, one-to-one and group · Dec 13, 2026

## 1. Purpose

This PRD defines every calling screen, state, and interaction for SaFFAtChAt. It is the input for Google Stitch. Generate light and dark versions of each screen in section 4. Keep the visual language identical to the chat screens in the UI Design PRD: teal primary, green accent, Roboto and Noto Sans Bengali.

Assumption: calls use the Stream Video Android SDK for ringing, group calls, and in-call controls. If the team picks Agora instead, only the in-call control layout changes; the screens here still apply.

## 2. Call types

- One-to-one audio call (P2P)
- One-to-one video call (P2P)
- Group audio call (up to 8 participants in v1)
- Group video call (up to 8 participants in v1; 4 tiles on screen, others in a scrollable strip)
- Switch from audio to video during a call

## 3. Design principles

- Controls work with one thumb. Primary controls sit in the bottom third.
- Video takes priority. Controls fade after 3 seconds without touch and return on tap.
- Status is always visible: duration, mute state, network quality.
- Red is used only for end-call and error states. Green is used for connected or active states.
- Every control has a screen reader label and a 48 dp touch target.

## 4. Screen list

1. Outgoing call (P2P)
2. Incoming call (full screen)
3. Incoming call heads-up notification
4. Active one-to-one audio call
5. Active one-to-one video call
6. Active group audio call
7. Active group video call
8. Participant grid (more than four people)
9. Picture-in-picture mini window
10. Call ended summary
11. Calls history
12. Call info sheet (participants and quality)
13. Add participants sheet
14. Permission request (camera and microphone)
15. Reconnect banner and call dropped state
16. Audio output picker

## 5. Screen specifications

### 5.1 Outgoing call (P2P)

- Full-screen blurred background of the contact photo.
- Top: contact name. Subtitle changes from Calling to Ringing, then to the timer when connected.
- Centre: circular avatar, 120 dp, with a pulsing ring while ringing.
- Bottom row: speaker toggle (left), End call (red, 72 dp, centre), camera or video toggle (right).

### 5.2 Incoming call

- Full-screen with contact photo and name.
- Small caps label above the name: SaFFAtChAt audio call or SaFFAtChAt video call.
- Two large buttons at the bottom: Decline (red, left) and Accept (green, right), 72 dp each.
- Video calls: swipe up to accept. Swipe down to decline.
- A Message button above the main buttons opens three preset replies: Call you later, Busy now, In a meeting.

### 5.3 Heads-up notification

- Shows caller avatar, name, and call type.
- Two actions: Accept and Decline.
- Full-screen intent when the phone is locked.

### 5.4 Active one-to-one audio call

- Background: blurred contact photo.
- Top bar: back chevron (minimises to the mini window), name, duration in 00:00 format, network icon.
- Centre: avatar with a green ring that pulses with the speaker voice.
- Bottom control bar, five buttons in a row: Mute, Speaker, Add participant, Video, End call (red, larger).
- Active state: filled green circle. Inactive: outlined circle. Muted mic: diagonal line over the icon.

### 5.5 Active one-to-one video call

- Remote video fills the screen.
- Local preview: rounded rectangle, 110 dp wide, top right. Draggable to any corner and snaps to the edge.
- Top bar sits on a dark gradient: name, duration, network icon.
- Bottom control bar: Mute, Camera on or off, Flip camera, Speaker, End call.
- Remote camera off: show the contact avatar and name on dark teal with a camera-off icon.

### 5.6 Active group audio call

- Grid of participant avatars: 2 per row for up to 4 people, 2 by 3 for up to 6, 2 by 4 for up to 8.
- Each tile shows the name below the avatar. The active speaker tile has a green border.
- Muted participants show a mic-off badge on their tile.
- Top bar: Group call title, participant count, duration.
- Bottom control bar as in 5.4. Add participant is always visible.

### 5.7 Active group video call

- Layout by count:
  - 2 people: full-screen remote, small local preview.
  - 3 to 4 people: 2 by 2 grid.
  - 5 to 8 people: 2 by 2 grid for the first four, with a horizontal strip of thumbnails at the bottom for the rest. Swipe to see more.
- Active speaker tile has a green border.
- Tile label: name in white on a dark translucent bar at the tile bottom.
- Tap a tile to pin it full screen; tap again to return to the grid.
- Controls and top bar behave as in 5.5.

### 5.8 Participant grid

- Full-screen grid for groups of more than four people.
- Two by three tiles per page with page dots at the bottom.
- Long press a tile for participant actions: mute, or remove if the user is an admin.

### 5.9 Picture-in-picture mini window

- Appears when the user leaves the call screen during a call.
- Floating rounded window: 160 dp by 90 dp for video, 200 dp by 56 dp for audio.
- Shows caller name and duration (audio), or live video (video).
- Tap to return to the call. Drag to any corner. Long press to end the call.

### 5.10 Call ended summary

- Shows call type, duration, participants, and time.
- Buttons: Call again, Message, Close.
- Missed calls are shown in red in the Calls history.

### 5.11 Calls history

- A Calls filter chip in the Chats tab.
- Each row: avatar, name, direction icon (incoming, outgoing, missed), call type icon, time, and a call-back button on the right.
- Long press a row to delete it from history for me.

### 5.12 Call info sheet

- Bottom sheet during a call with two tabs: Participants and Quality.
- Participants: name, mic and camera state, and a quality indicator for each.
- Quality: bitrate, latency, and packet loss in plain labels: Good, Fair, Poor.

### 5.13 Add participants sheet

- Searchable contact list with checkboxes.
- People already in the call are greyed and labelled In call.
- Bottom button: Add (n) in accent colour.
- Maximum 8 participants. Show a message when the limit is reached.

### 5.14 Permission request

- Shown before the first call.
- Explains why: camera is used for video calls, microphone for audio.
- Buttons: Allow, Not now. If denied twice, show Open settings.

### 5.15 Reconnect banner

- Yellow banner at the top of the call screen: Reconnecting...
- Turns green briefly when reconnected, then hides.
- If reconnect fails for 30 seconds, show Call dropped with a Retry button.

### 5.16 Audio output picker

- Bottom sheet with radio options: Phone speaker, Earpiece, Bluetooth (device name), Wired headset.
- The current choice uses the accent colour.

## 6. Interaction rules

- In video calls, controls auto-hide after 3 seconds. Tap the screen to show them.
- Double tap a remote video to switch between fit and fill.
- Pinch to zoom a remote video.
- Swipe down on the call screen to minimise to the mini window.
- A single tap on End call ends a one-to-one call, with a 3-second undo toast.
- In group calls, long press End call for 1 second to confirm.
- Do not end calls on device shake.

## 7. Visual states

- Connecting: pulsing ring on the avatar; text Connecting...
- Connected: ring stops pulsing; duration timer starts.
- Muted: mic icon with a red diagonal line; label Muted under the local preview.
- Camera off: avatar placeholder with camera-off icon.
- Poor network: yellow icon in the top bar. Tap to open the quality sheet.
- Ended: dark screen for 1 second, then the ended summary.

## 8. Colours for call screens

- Call background, light mode: dark teal #0B3D38 with a blurred photo. Call screens are always dark for video legibility.
- Call background, dark mode: #0B141A.
- Accept button: #25D366.
- Decline and End call: #D93025.
- Active control fill: #25D366 at 90 percent opacity.
- Inactive control outline: white at 60 percent opacity.
- Primary text on call screens: #FFFFFF. Secondary text: #C7D3D8.
- Reconnect banner: #F9AB00 with dark text.

## 9. Typography for call screens

- Contact name: 22sp Medium.
- Duration: 16sp with tabular numerals.
- Labels under controls: 12sp.
- Notification text: 14sp.

## 10. Accessibility

- Every control has a content description, for example: Mute microphone, double tap to unmute.
- Incoming call announces caller name and call type to screen readers.
- Colour is never the only state marker. Muted uses an icon and a label.

## 11. Stitch generation order

1. Incoming call (full screen)
2. Outgoing call (P2P)
3. Active one-to-one audio
4. Active one-to-one video
5. Active group audio
6. Active group video (2, 4, and 8 people variants)
7. Participant grid and mini window
8. Call ended summary and Calls history
9. Permission request, reconnect banner, audio output picker

For each screen generate light and dark variants where the spec allows. Keep the bottom control bar identical across all call screens.
