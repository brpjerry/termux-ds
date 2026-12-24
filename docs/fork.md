# termux-ds

A fork of [termux/termux-app](https://github.com/termux/termux-app) for dual-screen Android handhelds
such as the Retroid Pocket Duo. It keeps upstream's app id, `com.termux`, because Termux's packages
are built for that path. So it replaces Termux on a device rather than sitting beside it.

## What it adds

- **Extra keys on the bottom screen.** While Termux is on the top screen, its extra keys show on the
  second built-in screen and the terminal gets the whole top one. `extra-keys`,
  `terminal-toolbar-height` and the key bar toggle (hold KEYBOARD in the drawer) work as usual.
- **A row of [herdr](https://github.com/herdrdev/herdr) shortcuts** under Termux's own two rows, for
  herdr's default bindings with prefix `ctrl+b`:

  | Key | Tap | Swipe up |
  |---|---|---|
  | `^B` | the prefix alone | help |
  | `NEW` | new tab | close tab |
  | `◀TAB` | previous tab | copy mode |
  | `TAB▶` | next tab | next pane |
  | `GOTO` | go to | workspaces |
  | `SPLIT` | split side by side | split stacked |
  | `ZOOM` | zoom pane | detach |

  Setting `extra-keys` in `~/.termux/termux.properties` replaces all three rows.
- **Sidebar, keyboard and settings buttons** (☰ ⌨ ⚙) at the bottom edge of the bottom screen, with
  room for a keyboard above them. With gesture navigation Android takes the swipe that opens the
  sidebar, and a tap on the terminal doesn't bring up the keyboard while a program uses the mouse.
- **No navigation bar** on the top screen while the keys are on the bottom one. The home and back
  gestures still work. Android shows the bar again while a keyboard is open. `fullscreen = true` in
  `~/.termux/termux.properties` hides the status bar too.

## Branches

- `master` is an exact copy of upstream. Never commit to it.
- `ds` is the default branch: upstream plus our changes. Everything reaches it through a pull request.

To keep syncs easy, put new code in `com.termux.app.ds`, change upstream's files only where they have
to call it, and don't edit upstream's workflow files. Ours are the ones named `ds-*.yml`. Upstream's
only run on `master` and when someone publishes a release by hand, and aren't wanted here. GitHub can't
disable a workflow before it has been triggered once, so disable those that show up after a sync:

```sh
gh workflow list -R brpjerry/termux-ds
gh workflow disable -R brpjerry/termux-ds debug_build.yml    # and so on
```

## Syncing with upstream

```sh
git fetch origin                                  # first: the next line sets the FETCH_HEAD used below
git fetch https://github.com/termux/termux-app.git master
git push origin FETCH_HEAD:refs/heads/master      # refuses if master ever diverged
git switch -c sync-upstream origin/ds
git merge FETCH_HEAD
git push -u origin sync-upstream
```

Open a pull request into `ds` and merge it with a **merge commit**. Squashing drops upstream's history,
and the next sync would conflict with changes that are already in.

## Releasing

1. Pick the next number. It only ever goes up, also when upstream's version changes, because the
   APK's `versionCode` is 2000 plus that number and Android only installs an update with a higher one.
2. Tag the merged commit on `ds` and push the tag:

   ```sh
   git switch ds && git pull
   git tag v0.118.0-ds.1      # v<versionName in app/build.gradle>-ds.<number>
   git push origin v0.118.0-ds.1
   ```

`ds-release.yml` runs CI, builds the arm64 APK, checks its signature and version, and publishes it.

## The release key

- A PKCS12 keystore with one RSA 4096 key, alias `termux-ds`, valid until 2056. Its certificate's
  SHA-256 fingerprint is
  `16:DA:86:5E:AA:DE:3E:CC:A5:7E:5D:1E:72:62:95:20:35:EF:42:BF:AD:EF:73:DA:32:E6:20:18:35:47:7B:3F`.
- The repository's Actions secrets `RELEASE_KEYSTORE_BASE64` and `RELEASE_KEYSTORE_PASSWORD` hold it.
  Secrets can't be read back, so keep the original files backed up. Without the key, installed copies
  can't be updated.
- Plugin apps such as Termux:API only install next to an app signed with the same key, so F-Droid's
  and GitHub's builds of them don't work with this fork.

To sign a release build locally:

```sh
export RELEASE_KEYSTORE=/path/to/termux-ds-release.jks RELEASE_KEY_ALIAS=termux-ds
read -rs RELEASE_KEYSTORE_PASSWORD && export RELEASE_KEYSTORE_PASSWORD
export RELEASE_KEY_PASSWORD="$RELEASE_KEYSTORE_PASSWORD" TERMUX_SPLIT_APKS_FOR_RELEASE_BUILDS=1
export TERMUX_DS_VERSION_CODE=2001    # at least that of the installed release, or Android refuses the update
./gradlew :app:downloadBootstraps    # on its own and first, or the native build misses these files
./gradlew :app:assembleRelease       # app/build/outputs/apk/release/
```
