# Bottom-screen extra keys

Status: approved December 24, 2026. Written against upstream `e61a5bec`.

## Why

On a dual-screen handheld (Retroid Pocket Duo first), the bottom screen should just show Termux's
extra keys (ESC, /, -, HOME, ...). The top screen then belongs entirely to the terminal. The fork
has to stay easy to keep in step with upstream.

**Not goals:** a second terminal session or window, a new keyboard, renaming the app.
**Failure would be:** key taps pulling input away from the terminal, or a diff that conflicts with
upstream on every sync.

## Approaches

- **A. Termux moves its own key bar to the bottom screen (chosen).** Keys stay up whenever Termux is
  on screen, work with any keyboard and use the existing `extra-keys` setting. Costs a fork and a
  reinstall.
- **B. StickBoard adds the keys.** No fork, but the keys only show while StickBoard is open, and it
  can't read Termux's key settings.

## What it does

```
Top:     terminal at full height, no key bar

Bottom:  +--------------------------------------+
         | (small gap)                          |
         | ESC   /    -   HOME   ↑   END   PGUP |
         | TAB  CTRL  ALT   ←    ↓    →    PGDN |
         | ^B  NEW   ◀TAB  TAB▶ GOTO SPLIT ZOOM |   <- PR 3
         |                                      |
         |        StickBoard, when open         |
         +--------------------------------------+
```

- Keys show on the bottom screen while Termux is visible on the top one, and go away when it isn't.
- Tapping a key never moves focus: typing, the gamepad and the keyboard stay with the terminal.
- CTRL and ALT still apply to the next key typed on any keyboard.
- Falls back to the normal key bar when there is no second screen, it turns off, or Termux itself is
  running on the bottom screen.
- Only a built-in second screen counts, so a TV or monitor never takes the keys.
- The existing "toggle key bar" action and `terminal-toolbar-height` setting work on the bottom
  screen too.
- The swipe-over text box isn't available while the keys are on the bottom screen.
- The gap above the top row is needed for swipe-up keys, which trigger above the key's top edge.
- Room: gap 48 px + three 75 px rows = 273 px. StickBoard was measured starting at 286 px. The keys
  keep a fixed size and place, so they don't jump when the keyboard opens.

## herdr keys (PR 3)

A third row in the fork's default `extra-keys`. Setting `extra-keys` in `termux.properties` replaces
all of it, as today. These are herdr's default bindings, with prefix `ctrl+b`.

| Key | Tap | Swipe up |
|---|---|---|
| `^B` | prefix alone | help (`?`) |
| `NEW` | new tab (`c`) | close tab (`shift+x`) |
| `◀TAB` | previous tab (`p`) | copy mode (`[`) |
| `TAB▶` | next tab (`n`) | next pane (`tab`) |
| `GOTO` | go to (`g`) | workspaces (`w`) |
| `SPLIT` | split side by side (`v`) | split stacked (`-`) |
| `ZOOM` | zoom pane (`z`) | detach (`q`) |

## How it's built

- One new class in a new package, `com.termux.app.ds`, owns the bottom-screen window: a
  non-focusable `Presentation` hosting the existing `ExtraKeysView`. `TermuxActivity` gets small
  hooks (create, start, stop, reload style, toggle key bar).
- herdr keys use the macro support extra keys already have; the change is one default value.
- Unit tests cover which screen is picked and that the default keys parse. Focus, CTRL/ALT with
  StickBoard, and the fallbacks are checked on the Duo.

## Fork upkeep

- `master` is an exact copy of upstream. Our work lives on `ds`, which becomes the repo's default
  branch and takes every PR.
- To sync: fast-forward `master`, then merge it into `ds` through a PR. Steps go in `docs/fork.md`.
- Upstream's workflow files stay unedited and are switched off in the repo's Actions settings. Ours
  are separate files, for CI on `ds` and signed releases from tags, like stickboard-ds.
- Releases get their own signing key, stored like StickBoard's: `~/.android/release/` plus the repo's
  Actions secrets.
- Versions look like `0.118.0-ds.1`, with `versionCode` 2000 + the ds number. That stays above
  F-Droid's 1002, so F-Droid shouldn't offer its build as an update.

## Order

1. **PR 1:** fork setup (branches, CI, signing, release, `docs/fork.md`, this document).
2. **PR 2:** bottom-screen keys.
3. Uninstall F-Droid's Termux from the Duo (no backup, as agreed), install ours and test.
4. **PR 3:** herdr keys, then the first release.

Building locally first needs Android platform 36 and NDK 29.0.14206865 in `~/Android/Sdk`.

## Left to the builder

Exact spacing and labels, how the theme reaches the second window, and test structure.
