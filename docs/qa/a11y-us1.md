# Accessibility check: User Story 1 (safe onboarding)

Date: 2026-12-19. Scope: every US1 screen built so far (F-01 profile, F-02 gyms, F-03 members,
F-05 clients, F-06 staff assignments, F-07 screening, F-08 safety card).
Standard: WCAG 2.1 AA and constitution VIII (focus, keyboard, labels, dynamic type, reduced motion, 44 pt / 48 dp).

**How this was checked.** By reading the code and the shared tokens, and by running the unit tests of each app.
It was **not** done with VoiceOver, TalkBack or a browser accessibility tool. See "Still to do by hand".

## Screens

| Platform | Screens |
|---|---|
| Web (Angular) | Gyms list and new gym, Gym settings (members, invite), Profile, Clients list, Client detail (summary, edit form, Safety card, Trainer and nutritionist, PAR-Q+) |
| iOS | Profile and settings (Today toolbar), Health screening (PAR-Q+) |
| Android | Profile and settings (top bar) |

## Results

| Check | Result |
|---|---|
| Text contrast 4.5:1 | **Pass.** Computed from the tokens: secondary text 6.65 on cards and 5.96 on the page background; error text 6.54; success text 6.78; white on the accent button 4.96; chip pairs 5.41 to 5.93; label text 18.85. |
| Colour is never the only signal | **Pass.** Every status chip carries text ("Clearance needed", "Current", "Ended", "Invited") and an icon; errors have text. |
| Every input has a visible label | **Pass.** Web inputs sit inside `<label>`; the search boxes have `aria-label`; PAR-Q+ questions use `<fieldset>` with a `<legend>`. iOS and Android use labelled fields. |
| Keyboard and focus (web) | **Pass in code.** Every button, input, select, textarea and link sets a 2 px accent outline with 2 px offset. Forms submit with Enter. Tables use `<th scope="col">`, and the hidden "Actions" column header and the per-row button names are available to screen readers. |
| Touch targets 44 pt / 48 dp | **Pass in code.** Web buttons, inputs and radio rows use a 44 px minimum. iOS rows and buttons use 44 pt minimum. Android buttons and chips use `MinTouchTarget` (48 dp). |
| Errors and confirmations are announced | **Pass.** Web errors use `role="alert"` and confirmations `role="status"`. Android save and error text now use live regions (fixed this round). |
| Safety flags visible without interaction | **Pass.** The "Clearance needed" flag renders on load as an alert and has no dismiss control; only recording clearance removes it. |
| Loading, empty, error and success states | **Pass.** Every list and detail screen goes through the shared view-state component or the iOS and Android equivalents, with Retry and a request id on errors. |
| Dynamic type (iOS) | **Fixed.** The type tokens used fixed point sizes. They now scale with the Dynamic Type setting (`UIFontMetrics`), keeping the design sizes at the default setting. A unit test checks both. Android uses `sp`, which scales already. |
| Units switch semantics (web) | **Fixed.** It was marked as tabs without the tab pattern. It is now a labelled group of toggle buttons using `aria-pressed`. |
| Reduced motion | **Pass.** No US1 screen animates. |

## Fixed in this pass

1. iOS type tokens now honour Dynamic Type.
2. Web units toggle uses `aria-pressed` buttons in a labelled group instead of unsupported tab roles.
3. Android profile messages are live regions.

## Known gaps (not fixed)

- Web form errors are shown next to the field but are not linked to it with `aria-describedby` / `aria-invalid`, so a
  screen reader reads the message in page order rather than with the field. Applies to the gym, member, client and
  PAR-Q+ forms.
- The PAR-Q+ yes/no questions on iOS use a segmented picker with a hidden label; check how VoiceOver reads each one.

## Still to do by hand

Run VoiceOver (iOS, macOS Safari), TalkBack (Android) and a keyboard-only pass on the web app with the dev stack
running, and an automated scan (axe or Lighthouse) on the web screens. This file should be updated with those results
before the story is called done.
