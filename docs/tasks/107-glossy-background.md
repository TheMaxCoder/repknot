# 107 — Glossy dark background in the wallpaper's colours

Status: in progress · Starting commit: the commit "Keep exercise names as written" (106) · Branch: `main`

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

## Decisions and discoveries

## Verification

## Handoff
