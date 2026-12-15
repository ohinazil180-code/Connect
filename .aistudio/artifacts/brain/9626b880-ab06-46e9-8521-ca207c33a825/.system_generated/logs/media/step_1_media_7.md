---
name: "SaFFAtChAt"
description: "Warm, familiar Material 3 messaging design system for SaFFAtChAt with deep teal chrome, vibrant green accents, and bilingual Roboto + Noto Sans Bengali typography."
---

## Overview

SaFFAtChAt is a private, WhatsApp-inspired messaging experience built for a close circle of friends on Android. The design system balances instant familiarity with a crisp, modern Material 3 finish: deep teal top bars anchor navigation, warm sand-tinted chat canvases keep long conversations comfortable, and high-contrast typography in **Roboto** and **Noto Sans Bengali** ensures effortless legibility across English and Bangla.

## Colors

The palette pairs a grounded **Deep Teal** (`#075E54`) primary chrome with an energetic **Signal Green** (`#25D366`) accent for send actions, unread counts, and read receipts. Light mode uses a warm `#ECE5DD` chat canvas with `#DCF8C6` outgoing bubbles; dark mode shifts to deep slate-teal neutrals (`#0B141A` canvas, `#005C4B` outgoing bubbles) rather than pure black to prevent text halation.

- **Primary (`#075E54`):** Top app bars, primary action buttons, and active navigation highlights. Always paired with `#FFFFFF` foreground text.
- **Accent (`#25D366`):** Floating action buttons, send button, unread badges, and read ticks. Paired with `#111B21` dark ink when used as a button or badge surface to guarantee >= 4.5:1 contrast.
- **Semantic & Bubble Surfaces:** Outgoing and incoming message bubbles use distinct surface tokens in both light and dark modes, while destructive actions (Delete account, Block) use `#DC2626` with `#FFFFFF` text.

```yaml
colors:
  primary: "#075E54"
  on-primary: "#FFFFFF"
  accent: "#25D366"
  on-accent: "#111B21"
  error: "#DC2626"
  on-error: "#FFFFFF"
  call-bg: "#0B3D38"
  call-surface: "#124E48"
  on-call: "#FFFFFF"
  on-call-muted: "#C7D3D8"
  call-end: "#D93025"
  on-call-end: "#FFFFFF"
  call-reconnect: "#F9AB00"
  on-call-reconnect: "#111B21"
  light:
    surface: "#FFFFFF"
    on-surface: "#111B21"
    surface-container: "#F0F2F5"
    surface-container-low: "#F7F8FA"
    on-surface-variant: "#54656F"
    chat-bg: "#ECE5DD"
    incoming-bubble: "#FFFFFF"
    outgoing-bubble: "#DCF8C6"
    outline: "#D1D7DB"
  dark:
    surface: "#111B21"
    on-surface: "#E9EDEF"
    surface-container: "#202C33"
    surface-container-low: "#182229"
    on-surface-variant: "#8696A0"
    chat-bg: "#0B141A"
    incoming-bubble: "#202C33"
    outgoing-bubble: "#005C4B"
    outline: "#2A3942"
```

## Typography

Typography uses **Roboto** as the primary Latin typeface and **Noto Sans Bengali** for Bangla script, ensuring seamless bilingual rendering. Sizes follow the Android sp scale from the PRD, with 22px Medium for call contact names, 16px SemiBold for chat contact names, 15px Regular for message bodies, and 11px for timestamps and metadata. All layouts support scaling up to 200% without clipping.

```yaml
typography:
  call-name:
    fontFamily: "Roboto"
    fontSize: 22px
    fontWeight: 500
    lineHeight: 28px
    letterSpacing: 0px
  headline-md:
    fontFamily: "Roboto"
    fontSize: 20px
    fontWeight: 500
    lineHeight: 28px
    letterSpacing: 0px
  title-md:
    fontFamily: "Roboto"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Roboto"
    fontSize: 15px
    fontWeight: 400
    lineHeight: 21px
    letterSpacing: 0px
  body-md:
    fontFamily: "Roboto"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  body-bn:
    fontFamily: "Noto Sans Bengali"
    fontSize: 15px
    fontWeight: 400
    lineHeight: 22px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Roboto"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Roboto"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Roboto"
    fontSize: 11px
    fontWeight: 400
    lineHeight: 14px
    letterSpacing: 0.2px
```

## Layout & Spacing

The layout uses a **Fluid Grid** tailored for mobile-first Android viewports (390px) with a strict **4px base grid** and **16px horizontal screen margins**. Every interactive touch target—including icon buttons, chat rows, filter chips, and bottom navigation tabs—maintains a minimum 48px hit area.

```yaml
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 24px
  2xl: 32px
  page-margin: 16px
```

## Elevation & Depth

Surfaces rely on clean **1dp tonal elevation** and subtle hairline dividers (`outline`) rather than heavy drop shadows. Message bubbles sit directly on the `chat-bg` canvas with a crisp 1px subtle shadow for separation. Only the primary Floating Action Button (new chat) and floating "New messages" pill use elevated shadows (`shadow-md`) to signal floating hierarchy above scrollable lists.

## Shapes

The shape language pairs friendly rounded corners with directional message tails. Message bubbles use a **12px (`md`)** radius with a **4px (`sm`)** corner on the sender's trailing edge to create a natural speech-bubble tail. Cards, modal sheets, and reply quote blocks use **16px (`lg`)** or **8px (`DEFAULT`)**, while pills, avatars, unread badges, and the message composer input use **full (`9999px`)** pill radii.

```yaml
rounded:
  sm: 4px
  DEFAULT: 8px
  md: 12px
  lg: 16px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, responsive, and restrained. New messages enter with a 200ms ease-out fade and upward slide, while button presses compress subtly to `0.96` scale within 100ms. All non-essential animations honor `prefers-reduced-motion` and the in-app reduced-motion toggle.

```yaml
motion:
  new-message:
    duration: 200ms
    delay: 0ms
    timingFunction: ease-out
  button-press:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 250ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

- **Tone of Voice:** Warm, direct, and unpretentious—written for friends, not enterprise teams.
- **Capitalisation:** Sentence case for headings, buttons, settings rows, and empty states ("Start a chat", "Continue with Google").
- **Terminology:** Use "Chats", "Groups", and "Profile" consistently across the 3-tab bottom navigation. Use "Draft:" in accent color for unsent message previews.
- **Action Labels:** Verb-first and clear ("Start a chat", "Create group", "Log out", "Delete account").
- **Timestamps & Accessibility:** Use 12-hour format (`9:40 AM`) with `tabular-nums`. Never rely on color alone for status: pair read ticks with distinct shapes (single check = sent, double check = delivered, filled/accent double check = read).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Input Field** → `@components/input-field.html` — `input-field-text`, `input-field-icon`
- **List** → `@components/list.html` — `list-single`, `list-two-line`, `list-leading-icon`, `list-trailing-action`, `list-interactive`, `list-interactive-2`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`
