# v1.4.0 build plan (working note)

SHIPPED: v1.4.0 is published (versionCode 6, tag v1.4.0, asset app-release.apk, CI run
49384764492). The card preview was cut on purpose and moves to v1.4.1; its steps are still at the
bottom of this file. Do not push to main without a fresh versionName: the release workflow refuses
to overwrite an existing tag.

Status when this note was written: `main` has the home rework committed (`0e0353e`), not pushed.
v1.3.1 (fullscreen fix) is published and reported. Do not push until versionCode 6 / versionName
1.4.0 are in `app/build.gradle.kts`, or CI refuses to overwrite the v1.3.1 tag.

## Decisions from main (19:50)
- Gestures: vertical drag stays brightness (left half) / volume (right half). Fullscreen is entered
  by a quick upward swipe from the bottom edge of the video and left by a downward swipe from the
  top edge. Do not move brightness and volume to the outer edges.
- No mock renders. Only real renders are acceptable, and this box cannot make one (no layoutlib, no
  emulator, no Robolectric screenshot setup). Send the APK instead.
- Push every step to the `v1.4.0-wip` branch, not main (a main push runs the release workflow and it
  refuses to overwrite the v1.3.1 tag). Merge to main only with the version bumped.
- Tab icons: solid silhouettes in the bottom-nav family, ain for عربي, sparkle for هنتاي, accent
  tint as the selected state; the nav play mark is now solid too (ic_tab_feed.xml).

## Done
- Home: vertical `VerticalPager`, one video per screen, `ui/common/VideoPageCard.kt` shared with the
  feed, "الأكثر مشاهدة" row removed from `CatalogueRepository` and from the UI, fixed header with
  the category strip, quiet resume refresh, rotation kept.

## State at 20:16 (branch v1.4.0-wip, commit e907e92)
Done and compiling: home vertical + most-watched row gone, three-column browse grid with the
compact card, YouTube-style player with edge swipes, mini-player, watch page (title, views, action
row, queue as a three-column grid), tab icons in the nav family. Lint 0 errors, 52 unit tests pass.

Only the card preview is left, then the release steps below. Nothing is device-tested.

## To do, in order
1. Player controls: DONE except the edge swipes.
   - done: top row (back, title, overflow), bottom times + scrubber row and the button row
     (play/pause, next, fullscreen, gear), gear menu with quality/speed/loop, lock + PiP + rotate +
     aspect in the overflow, auto-hide ~4s, circular double-tap ripple.
   - left: edge swipes. Bottom-edge upward swipe enters fullscreen, top-edge downward swipe leaves
     it, both through `PlayerViewState`. The drag handler in `NativePlayer.kt` (~line 358) already
     decides horizontal vs vertical; add an edge zone check there before the brightness/volume
     branch, and leave brightness/volume untouched in the middle. Extend `PlayerViewStateTest`.
2. Mini-player: in-app overlay only (main confirmed: no foreground service, no notification, dying
   when backgrounded is fine). One shared `ExoPlayer` owner in the activity-scoped container; a
   small window that can be dragged, tapped to reopen, dismissed.
3. Watch screen: title, meta, tag chips, then rows "اللي من بعد" (the queue), same category, same
   performer. Tapping a row swaps the video in place; the list stays scrollable while the player or
   the mini-player runs. Rows come from the catalogue, so keep them thin rather than padding.
4. Grid presentation: 3 columns on a phone, Sitara palette and radii, duration pill, one meta line
   (channel + views + verified badge), two-line title, category chips row, 3-dot overflow.
5. Chip icons: عربي and هنتاي vectors in Sitara's style. Main has files being designed; if they have
   not arrived, draw our own and say so in the report.
6. Card preview, the only feature left:
   - `SettingsStore`: add `previewEnabled` (default true) and `previewOnWifiOnly` (default true) with
     their keys, and two switches in the settings screen next to the player rows.
   - Gate: enabled, and either Wi-Fi or the opt-in is on. Check with ConnectivityManager.
   - Feed page (`FeedScreen.kt`, the private `FeedPage`): dwell timer of 500ms on the current page
     only, cancelled when the page changes or the user scrolls; long-press starts it immediately.
   - Resolve with `container.tube.resolve(pageUrl)` (suspend), then play muted in place of the
     thumbnail with one reused ExoPlayer, released when the page changes. One preview at a time.
   - If anything in it misbehaves on the phone, it is the first thing to cut: say so in the release
     note so he knows what to turn off if the app gets warm.
7. Bump to versionCode 6 / versionName 1.4.0, check the bump actually landed, run tests + lint,
   merge v1.4.0-wip to main and push, watch CI, verify the published asset the usual way.

## Standing constraints
- No source names, no "AI" wording, no "native/via AdultEmbed" chip on any visible surface.
- Never claim the history stays on the device; a home refresh sends the last-watched id plus the
  derived category or performer.
- Sitara's own design language stays; the reference screenshot was layout only.
- Nothing is device-tested: say so in every report.
