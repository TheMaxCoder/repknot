# 107 — Glossy dark background in the wallpaper's colours

Status: done · Starting commit: the commit "Keep exercise names as written" (106) · Branch: `main`

## Outcome
Every screen sits on one near-black background with a soft glow of the wallpaper-derived colours in the top
left and bottom right corners, and cards, bars and the Log button look like tinted glass on it.

Visual reference (ignored by Git): `work/ui-exploration/glossy-background.html`, mode "Dark gradient", both
phones, all four colours. The owner chose this strength as is (2026-12-24). A blurred real wallpaper was
rejected: readability depends on the picture, and Android may turn window blur off.

## Scope
In: theme, app root, Home, Progress, History, Settings, preview, editor, finished and conflict screens, logger.
Out (do not modify): behaviour, text, layout and spacing; data and domain; `docs/features.json`,
`docs/status.md`; notifications. No new dependency, no blur, no runtime shader.

## Behaviour
- One background drawn once at the app root, static (no animation), edge to edge behind the system bars:
  base close to the reference's `--base`, glow 1 from `primaryContainer`, glow 2 from `tertiaryContainer`,
  a faint diagonal sheen. Colours come from the colour scheme, so Android 12+ follows the
  wallpaper and older phones use the fixed scheme (give it fitting container colours). Cache the brushes.
- Screens and scaffolds are transparent over it. No screen shows through another during tab or back
  transitions.
- One shared glass style for cards and bars: translucent light tint, hairline edge, slightly lighter top
  edge, in `ui/theme`; every current `surfaceContainer` card uses it. Status and coach-note colours keep their meaning.
- Solid: bottom sheets, dialogs, menus, the exercise list, snackbars, a row being dragged, and any bar
  that content scrolls under. Tint them slightly with `primaryContainer`.
- The launch background matches the base. Body text keeps 4.5:1 and large text 3:1 on every surface
  at the glow's brightest point: a JVM test computes it from the shared constants, for the fixed scheme and
  for the reference's four colour sets as stand-ins for wallpaper colours (Android 12+ uses those, not
  the fixed scheme).

## Risks
| What could go wrong | Harm | Step | Check |
|---|---|---|---|
| Text is too faint where the glow is brightest | sets misread in the gym | 2 | JVM contrast test: fixed scheme and four wallpaper colour sets |
| A card, bar or dialog keeps its old solid colour, or a solid one turns see-through | cosmetic | 4 | Open Home, Progress, History and Settings, then start a workout and open its exercise list: cards look like tinted glass over one background, and the exercise list is solid |
| One screen shows through another while switching tabs | looks broken | 4 | Switch Home, History, Progress and back, a screenshot right after each tap: only one screen's text is visible |
| Text scrolls visibly under a bar | hard to read | 4 | Scroll History and Settings halfway: no list text shows through the top or bottom bar |
| The look is cheap, or unreadable in bright light | the task fails its purpose | 6 | Owner, on the phone in the gym |

## Progress
- Built and checked on the emulator (commit "Put every screen on one glowing dark background").
  Next: the lead runs the full e2e suite on the final commit and the change review.

## Decisions and discoveries
- Glow strengths are 42% (top) and 38% (bottom), lower than the sample's 62% and 52%: the scheme's
  containers are lighter than the sample's colours. The corners measure close to the sample.
- Base is `surfaceContainerLowest`; solid surfaces are the scheme's surface containers with 20% primary
  container, set once in the theme so sheets, menus and dialogs need no call-site change.
- The coach brief card is glass like the sample's, not a solid `primaryContainer` card; its title is in
  `primary`. Coach-note kind colours and the dip alert's error colour are unchanged.
- The finish bar and the editor's rest strip are clear with a hairline: they end above the system bar
  inset, where a tint stopped short of the screen's edge. The navigation and preview bars are tinted.
- Editor rows are clear at rest and solid only while dragged or swiped; the red swipe backdrop is
  composed only mid-swipe.
- Tabs and back have no animation, so no screen shows through another; a recording confirmed it.
- Launch colour: system surface on Android 14+, a near-black close to it on 12 and 13, the fixed base below.
- Text on the status colours (overtime, error container) is as before.

## Verification
- `scripts/check`: passed, including `GlassContrastTest` (fixed scheme, brightest corners).
- `scripts/e2e` with start-and-discard-workout, history-opens-workout, logger-advance-undo: all passed.
- Emulator, synthetic account: Home, Progress, Body and its dialog, History and a workout, Settings,
  preview, editor (drag, swipe, rest strip), logger (first set, resting, past target, list, sheet,
  dialogs), finished workout, coach notes (a synthetic note), font scale 1.3, tab switching, and
  green, orange and violet system colours as well as the default.

## Handoff
- Done on `8e9e69e`: `scripts/check` passed, `scripts/e2e` 16 of 16, last change review without findings.
  Next: install on the owner's phone (it was not connected), then the owner's look in the gym; push on their word.
- Change reviews: `docs/reviews/push/2026-12-24-470832e.md` and `2026-12-24-cf02864.md`; findings triaged there.
- Not verified: the full e2e suite, Android below 14, a physical display (banding, strength), the
  snackbar, and the launch frame by eye.
