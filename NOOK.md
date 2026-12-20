# nook launcher — soft fork of mLauncher

nook launcher is [mLauncher](https://github.com/CodeWorksCreativeHub/mLauncher)
(GPL-3.0) with the nook design and a few extra features. It is a **soft fork**:
upstream stays the base, and we merge its releases in, so nook code has to stay
out of upstream's way.

| | |
|---|---|
| app ID | `de.nbax.nook.launcher` (debug: `.debug`), installs next to stock mLauncher |
| flavor | `nook`, in upstream's `channel` dimension |
| version | upstream versionCode × 100 + `nook/REV` → `1.12.3 Build 0-nook.1` = `112030001` |
| remotes | `origin` = nookware/nook-launcher, `upstream` = mLauncher (push disabled) |

## The rules

1. **Upstream files get hooks, not features.** Nook code lives in paths nook owns.
   An upstream file only gets the smallest possible hook (a line or a call) that
   points into nook code. Every hook is listed under *Hooks* below.
2. **Paths nook owns** (never conflict on merge):
   `NOOK.md`, `nook/`, `app/nook.gradle`, `app/src/nook/`, `.github/workflows/nook-*`,
   `themes/nook-*`.
3. **Resources come before code.** The `app/src/nook/` source set *overrides* `main`
   resources of the same name (colors, fonts, strings, drawables, even layouts),
   and its `AndroidManifest.xml` is merged in (permissions, services). Reach for
   that before editing upstream files.
4. **Data comes before resources.** mLauncher already imports themes
   (`themes/*.mtheme`, JSON color keys) and keeps its look in prefs. The nook
   palette ships as `themes/nook-*.mtheme` plus first-run defaults, not as edits
   to upstream colors.
5. **Kotlin:** new classes go in `app/src/nook/java/…/nook/`. A flavor source set
   can't replace a `main` class, so when nook behaviour has to run inside upstream
   code, put a no-op extension point in `main` (one hook) and register the nook
   implementation from the nook manifest (an `androidx.startup` initializer), so
   other flavors stay untouched.
6. **Don't restyle by rewriting.** Settings is Compose (`SettingsComposable.kt`,
   `style/SettingsTheme.kt`): theme it, don't rebuild its layout.
7. **Merge upstream releases** (`x.y.z.w` tags), not every commit on `main`. If a
   tag no longer builds (upstream pins Kotlin dev/RC builds that disappear, which
   happened with 1.12.3.0), take upstream `main` at a commit that does.
8. **Keep the footprint small.** `nook/footprint.sh` lists every upstream file
   nook touches; CI prints it on every build. If it grows, find a hook instead.
9. **Fixes that aren't nook-specific go upstream** as PRs to mLauncher, so they
   leave our footprint.

## Hooks into upstream files

| file | hook | why |
|---|---|---|
| `app/build.gradle.kts` | `apply(from = "nook.gradle")` at the end | the nook flavor, versioning, signing, labels |
| `app/src/main/java/…/style/Color.kt` | 5 dark-mode color constants set to Ramen | Compose settings colors are Kotlin constants no resource can override; on a conflict, take upstream's file and re-set the 5 values (they're marked `// nook:`) |

## Theme

The palette's source of truth is the desktop's: `~/proj/kde-rice/palettes/*.json`.

```sh
nook/gen-theme.py      # after a palette change; commit what it writes
```

It writes (generated, don't edit by hand):
- `app/src/nook/res/values{,-night}/colors.xml`: every upstream color name mapped to
  a Ramen role, plus `nook_*` names for nook code. `values-night` too, because
  upstream's `values-night` would otherwise win in dark mode.
- `app/src/nook/assets/themes/nook-{ramen,cocoa}.mtheme` and `themes/nook-*.mtheme`:
  mLauncher theme files (Settings → theme import works in any mLauncher).

On first run `nook/NookTheme.kt` (started by `NookInitProvider`, registered in the
nook manifest only) applies the Ramen `.mtheme` via upstream's `Prefs.loadFromTheme`,
copies Geist SemiBold into upstream's "Custom" font slot, forces dark mode and sets
the dot-grid wallpaper (home screen only). After that they're ordinary settings.
Bump `THEME_VERSION` to re-apply on existing installs (overwrites color picks).

Fonts: Geist (`assets/fonts`, OFL, license file next to it).

## Home screen

`app/src/nook/java/…/nook/home/` is nook's own home screen (Compose), the "Home" board of
the nook launcher design: block clock (scaled to the width), date + battery, weather row
(own Open-Meteo call: temperature, rain chance, wind, sunset; location from upstream's
weather settings), `TODAY // AGENDA` (calendar provider, asks for permission on tap), home
apps with category hues, the shortcut column, the handle, and `HOME // OPTIONS` on hold.
Gestures: swipe up = drawer, down = notifications, left = camera, right = Kagi News,
double tap = lock, hold = options.
Shortcut column: Calendar (first non-Google calendar app; the agenda tap opens it too), Home Assistant, Passwords (NordPass…), Phone.

It is swapped in without touching upstream code: `NookFragments` sets a FragmentFactory on
the activity before its onCreate (registered from `NookInitProvider`), which hands out
`NookHomeFragment` when the nav graph asks for upstream's `HomeFragment`. Destination ids and
actions stay upstream's; home apps, launching (incl. locked apps) and the drawer are upstream's.
`NookDefaults` fills the six home slots on a fresh install (only if all are empty).

The drawer (`NookDrawer.kt`) is the design's "App drawer" board, a sheet over the home instead of
upstream's AppDrawerFragment: `APPS // SEARCH`, search focused on open, rows with category hue and
work-profile mark, first hit highlighted and opened by ⏎ (web search when nothing matches).
Data and behaviour stay upstream's: `MainViewModel.appList`, hidden apps (`prefs.hiddenApps`),
locked apps (`prefs.lockedApps`, fingerprint via `launchApp`), app aliases, "auto open app"
(single match opens; nook switches it on once). Hold a row: put on home, lock, app info, hide,
uninstall. Letters typed on a hardware keyboard on the home open it with that letter.
Picking an app for a home slot still uses upstream's drawer.

Upstream settings nook switches once on first run of a version that has them (each with its own
key in the `nook` prefs, so turning them back in the launcher settings sticks): lock orientation
(portrait), auto open app, status bar hidden.

## Updating the phone

Obtainium can't install on this phone: the work profile (Intune) sets "no installs from unknown
sources" for the whole device. adb installs still work, so updates go through `nook/update.sh`:
it downloads the newest `nook/*` GitHub release, refuses it unless it's signed with the nook key
(cert SHA-256 b0e1dd75…) and newer than what's installed, then `adb install -r`.

USB debugging can stay off. Turn on **Wireless debugging** (Developer options → Debugging über
WLAN) while on home WiFi, run `nook/update.sh` (it finds the phone via mDNS), turn it off again.
The PC is already paired (it was allowed over USB). Wireless debugging also switches itself off
when the phone leaves that WiFi.

## Daily commands

```sh
nook/build.sh debug --install     # build nookDebug, adb install
nook/build.sh release --install   # signed with the nook key, same as CI releases
nook/footprint.sh [--diff]        # upstream files nook touches
nook/sync.sh [tag]                # merge an upstream release into sync/<tag>, build, show footprint
```

`nook/build.sh` passes dummy `KEY_*` values because upstream's release
signingConfig demands them while Gradle configures, even for debug builds.

Toolchain: Android SDK in `~/Android/Sdk` (platform `android-37.0`,
build-tools 37), system JDK 25 works locally, CI uses Temurin 21.

## Syncing with upstream

```sh
nook/sync.sh                      # newest release tag, or: nook/sync.sh 1.13.0.0
# conflicts → resolve (keep the hook, take upstream's side for everything else), commit
nook/build.sh debug --install     # try it on the phone
git switch main && git merge --ff-only sync/<tag> && git push
```

The nook revision starts over at 1 on every upstream version (`nook/REV`).
Never push upstream's tags to `origin` (`git push --tags`); our tags are `nook/…`.

## Releases

Bump `nook/REV` for a nook-only release, commit, then:

```sh
git tag nook/1.12.3.0-1 && git push origin nook/1.12.3.0-1
```

CI (`.github/workflows/nook-build.yml`) builds the signed release and publishes
`nook-launcher-<version>.apk` as a GitHub release. Obtainium on the phone tracks
`github.com/nookware/nook-launcher` releases.

## Signing

The nook release key is **not** in the repo:

- desktop: `~/.local/share/nook-launcher/nook-release.jks`; path and passwords in
  `~/.gradle/gradle.properties` (`NOOK_KEYSTORE`, `NOOK_STORE_PASSWORD`,
  `NOOK_KEY_ALIAS`, `NOOK_KEY_PASSWORD`)
- CI: repo secrets `NOOK_KEYSTORE_BASE64`, `NOOK_STORE_PASSWORD`, `NOOK_KEY_PASSWORD`
  (the alias `nook` is plain text in the workflow: as a secret, GitHub masks the word
  "nook" in every log)
- certificate SHA-256 `b0e1dd75d1b689c8f0dd8de1fa6281d765d83c2fc72dcc2267ffe29cef5da985`

**Losing this key means the phone can't update without uninstalling (and losing
launcher settings). Keep a backup.**

## GitHub Actions

Upstream's workflows (release, nightly, issue bots…) must never run here. They
are disabled one by one in the repo's Actions settings; only `nook build` is
enabled. Check again after an upstream sync adds a new workflow:

```sh
gh workflow list --all -R nookware/nook-launcher
```
