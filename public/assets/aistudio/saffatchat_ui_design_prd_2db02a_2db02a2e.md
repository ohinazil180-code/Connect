# SaFFAtChAt — UI Design PRD

Android (Kotlin, Jetpack Compose, Material 3) · Target: friends group · Draft v1 · Dec 13, 2026

## 1. Overview

SaFFAtChAt is a WhatsApp-style private messaging app for a small circle of friends. This PRD defines the UI/UX scope, screen structure, design system, and interaction rules for the first release. It is the source brief for Google Stitch screen generation and for Compose implementation.

The v1 scope covers the 52 features the user selected, plus the suggested additions in the features file. Features are grouped into a release tier: Must (v1), Should (v1.1), Could (later).

## 2. Goals

- Let a user sign in with phone OTP or Google and start chatting within two minutes.
- Make the chat list and chat screen feel familiar to WhatsApp users, with a clean modern finish.
- Deliver real-time text, media, and read receipts with no visible lag on a mid-range Android phone.
- Keep privacy controls easy to find and understand.

## 3. Non-goals (v1)

- Desktop or web client.
- Public channels at scale and AI moderation.
- Voice and video calls (planned for v1.1).
- Stories/status, live location, and disappearing messages (planned for v1.1).

## 4. Users and key journeys

Primary user: a young adult on Android who already uses WhatsApp and wants a private group of friends.

Journey A, first sign-in: Splash → Login (phone or Google) → OTP verify → Profile setup (name, photo) → Chat list (empty state with "Start a chat").

Journey B, send a message: Chat list → open chat → type → send → see Sent tick → Delivered → Read (blue or accent tick).

Journey C, create group: Chat list → New chat → New group → pick members → name and photo → Create → group chat opens.

Journey D, privacy: Profile → Privacy → set last seen and profile photo visibility → confirm change.

## 5. Information architecture

Bottom navigation (3 tabs for v1): Chats, Groups, Profile. Settings and Privacy sit under Profile.

Screens:

1. Splash
2. Login (phone and Google)
3. OTP verification
4. Profile setup
5. Chat list (with search, filter chips: All, Unread, Groups)
6. Chat screen (1:1 and group)
7. Message info sheet
8. Forward picker
9. New chat / New group
10. Group info
11. Group admin and member permissions
12. Media gallery
13. Chat search
14. Profile
15. Settings
16. Privacy
17. Notifications settings
18. Blocked users
19. Storage and data usage
20. Help and feedback

## 6. Design system

### Color

- Primary (top app bar): #075E54
- Accent (send button, unread badge, read tick): #25D366
- Outgoing bubble: #DCF8C6 (light), #005C4B (dark)
- Incoming bubble: #FFFFFF (light), #202C33 (dark)
- Chat background: #ECE5DD with a subtle pattern (light), #0B141A (dark)
- Text primary: #111B21 (light), #E9EDEF (dark)
- Text secondary: #667781 (light), #8696A0 (dark)
- Minimum contrast: 4.5:1 for body text.

User can choose a theme color in Settings (theme\_color). The default is the WhatsApp-inspired palette above.

### Typography

- Font: Roboto (Android default); Noto Sans Bengali for Bangla text. Bengali support is required (bengali\_font, multi\_language).
- Contact name: 16sp SemiBold. Message text: 15sp Regular. Timestamp and meta: 11sp. Screen title: 20sp Medium.
- Support Android font scale up to 200% (accessibility).

### Shape, spacing, elevation

- Bubble corner radius: 12dp, with a 4dp tail corner on the sender side.
- Cards and sheets: 16dp radius.
- Spacing grid: 4dp base; screen margin 16dp.
- Touch targets: minimum 48dp.
- Elevation: flat surfaces with 1dp tonal elevation; floating action button uses 6dp.

### Motion

- New message: fade-in and slide-up, 200ms, ease-out.
- Button press: scale to 0.96, 100ms.
- Reduced-motion setting disables non-essential animation (accessibility).
- Haptic tick on long-press and on send (haptic\_feedback), off by default if the system reduces haptics.

### Components

Message bubble (text, image, video, voice, document, location, contact, reply-quote, forwarded label), Chat list row, Search bar, Filter chip, Bottom navigation, Top app bar with avatar and status subtitle, Composer (emoji, attachment, text field, send or mic), Typing indicator, Read tick, Unread badge, Date divider, Empty state, Shimmer placeholder, Context menu (copy, reply, forward, star, delete, react), Reaction picker, Bottom sheet, Toast or snackbar.

## 7. Screen specifications

### 7.1 Login

- Centered logo, "Continue with phone" field with country code picker, "Continue with Google" button, terms text.
- Continue button disabled until the number is valid.
- Error states: invalid number, network error.

### 7.2 OTP verification

- Six digit boxes, auto-advance, paste support.
- Countdown of 60 seconds with a "Resend" action after it ends.
- Auto-read OTP where the platform allows it.

### 7.3 Profile setup

- Avatar picker (camera or gallery), name field (required), optional bio.
- "Done" starts the chat list.

### 7.4 Chat list

- Top app bar: app name, search icon, menu.
- Search bar under the app bar; filter chips below it.
- Each row: avatar (left), name and last message preview (center), time and unread badge (right). Pinned chats sit at the top with a pin icon. Muted chats show a mute icon.
- Swipe left: archive. Swipe right: mute or pin (swipe\_gestures).
- Draft shows "Draft:" in the preview in accent color.
- Floating button bottom right: new chat.
- Empty state: illustration and "Start a chat" button.
- Loading: shimmer rows.

### 7.5 Chat screen

- Top bar: back, avatar, name, subtitle ("online", "last seen today at 9:40", or "typing..."). Tap opens contact or group info.
- Message list: newest at bottom, auto-scroll on send. When the user has scrolled up, show a "New messages" pill with count.
- Date dividers (Today, Yesterday, date).
- Message bubbles: sender name in group chats, reply quote block, forwarded label, time and read tick at bottom-right inside the bubble.
- Long press: context menu and reaction bar.
- Composer: emoji button, attachment button (opens sheet: image, video, document, location, contact, GIF), text field (multi-line, grows to 5 lines), send button when text exists, mic button when empty (hold to record voice note).
- Send is disabled when the field is empty.
- Typing indicator appears above the composer.
- Offline: messages show a clock icon until sent; queued messages send on reconnect.

### 7.6 Message info sheet

- Rows: Sent, Delivered, Read, each with date and time. Group chats list members per status.

### 7.7 New chat and new group

- Contact list (from phone contacts that use the app) with search. Multi-select for group.
- "Create group": group name, optional photo, "Create" button.

### 7.8 Group info

- Header with photo, name, description, member count.
- Actions: add members (admins), invite link, media gallery, mute, notifications, exit group.
- Member list with admin badge. Long press a member for admin actions (admin only).

### 7.9 Media gallery

- Tabs: Media, Links, Docs. Grid of thumbnails, tap opens full screen viewer with share and save.

### 7.10 Profile

- Large avatar with edit icon, name with edit, status or bio, phone number (read only), QR code for adding contacts, Settings row, Log out at the bottom.

### 7.11 Settings and Privacy

- Settings list: Privacy, Notifications, Storage and data, Chat wallpaper, Theme (light, dark, system), Language (English, Bangla), Font size, Blocked users, Help, Log out, Delete account (red, with confirmation).
- Privacy: last seen, profile photo, about, who can add to groups (everyone, contacts, nobody), read receipts toggle, online status toggle, app lock, chat lock, screenshot block toggle.
- Destructive actions use a confirm dialog with a clear word such as "Delete".

### 7.12 Notifications

- Toggles: message notifications, group notifications, preview on lock screen, quiet hours with time pickers, sound and vibrate.

## 8. Interaction and micro-UX rules

- Every destructive action asks for confirmation.
- Undo snackbar for delete and archive (5 seconds).
- Failed send shows a red exclamation with tap to retry.
- Empty states always include one clear next action.
- Loading uses shimmer for lists and a small progress indicator for actions.
- Keyboard never covers the composer; list scrolls to keep the last message visible.
- Back gesture closes sheets before leaving a screen.
- Dark mode follows the system by default, with a manual override.

## 9. Accessibility

- Content descriptions on all icons and avatars.
- Screen reader order follows visual order; announce new messages politely.
- Support large font sizes without clipping; test at 200%.
- Color is never the only signal: read ticks also differ in shape (single, double, double filled).
- Touch targets at least 48dp.

## 10. Localization

- English and Bangla. All strings in resources. Bangla digits option for times and counts.
- Right-to-left is not needed for v1, but layouts must not assume fixed text width.

## 11. Release tiers

Must (v1): phone OTP and Google sign-in, profile setup, chat list with search and filters, 1:1 and group text chat, media sharing (image, video, document), read receipts and typing indicator, reply, forward, copy, delete, reactions, push notifications, block and report, privacy settings, dark mode, Bangla and English, empty and loading states.

Should (v1.1): voice notes, voice and video calls, pinned and starred messages, scheduled messages, disappearing messages, view-once media, polls, group events, stories, chat lock, link preview, backup and restore.

Could (later): AI features (smart reply, tone rewrite, grammar fix, image generation, moderation), live location, QR contact add, multi-account, offline mode, multi-device.

## 12. Success criteria

- A new user completes sign-in and sends a first message in under two minutes in usability testing.
- Message send-to-displayed latency under 500 ms on Wi-Fi for the friends group.
- Zero critical accessibility failures in a TalkBack pass on the core chat flow.
- At least 8 of 10 test users can find Privacy settings without help.

## 13. Open questions

- Should the group size limit be 50 or 256 members for v1?
- Confirm the final brand name spelling (SaFFAtChAt).
- Decide whether the AI features use a Gemini API key owned by the developer or the user.
- Is end-to-end encryption required in v1 or can it wait until v1.1?

## 14. Handoff to Google Stitch

Use sections 6 and 7 as the input for Stitch. Generate light and dark versions of each screen in section 5. Keep the bottom navigation and top bar identical across screens. After generation, export the screens and compare against section 9 for contrast and touch size before Compose implementation.
