# v1.4.0 build plan (working note)

Status when this note was written: `main` has the home rework committed (`0e0353e`), not pushed.
v1.3.1 (fullscreen fix) is published and reported. Do not push until versionCode 6 / versionName
1.4.0 are in `app/build.gradle.kts`, or CI refuses to overwrite the v1.3.1 tag.

## Done
- Home: vertical `VerticalPager`, one video per screen, `ui/common/VideoPageCard.kt` shared with the
  feed, "الأكثر مشاهدة" row removed from `CatalogueRepository` and from the UI, fixed header with
  the category strip, quiet resume refresh, rotation kept.

## To do, in order
1. Player controls, YouTube layout (`NativePlayer.kt` overlay block, ~line 480-605):
   - top row: back, title (one line), overflow; bottom row: play/pause, next, elapsed, thin scrubber,
     total, fullscreen, gear.
   - gear opens a menu with quality / speed / loop. Lock, PiP, rotate and aspect move into the
     overflow menu; the old four-button row goes away.
   - auto-hide after ~3.5s of no input, any tap shows again; menus keep controls hidden.
   - double-tap left/right = ±10s with a circular ripple (replaces the flat `DoubleTapIndicator`
     oval); horizontal drag scrubs; vertical drag on the left half is brightness, right half volume
     (`VerticalPill` already exists).
   - swipe up = fullscreen, swipe down = leave fullscreen, through `PlayerViewState`.
   - all of it still goes through `PlayerViewState.onBack()` so the v1.3.1 fix is preserved; extend
     `PlayerViewStateTest` for the loop and menu states.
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
6. Card preview: after 400-600ms dwell or long-press, muted inline clip, one at a time, cancelled on
   scroll away, one reused ExoPlayer instance, Wi-Fi only by default with a mobile-data opt-in in
   settings. Report it as the most likely thing to stutter or heat a MediaTek phone.
7. Bump to versionCode 6 / versionName 1.4.0, check the bump actually landed, run tests + lint,
   push, watch CI, verify the published asset the usual way.

## Standing constraints
- No source names, no "AI" wording, no "native/via AdultEmbed" chip on any visible surface.
- Never claim the history stays on the device; a home refresh sends the last-watched id plus the
  derived category or performer.
- Sitara's own design language stays; the reference screenshot was layout only.
- Nothing is device-tested: say so in every report.
