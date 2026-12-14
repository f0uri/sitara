# v1.4.1 plan (working note)

SHIPPED: v1.4.1 published (versionCode 7, CI run 49393479013). In it: one-query related grid, home
three-column endless grid with a disk cache for its first page, عربي/هنتاي grids from the sites'
own listings, catalogue-first search with the sites as fallback, long-press card preview with a
Wi-Fi gate, no source credits in the UI, hard ceilings on the catalogue client.

Still open, next: per-source timeouts on the site fetches, cache beyond the home first page, the
light-mode pass, and anything a device run turns up. Never push to main without a fresh
versionName: the workflow refuses an existing tag.

Branch `v1.4.1-wip` off main (v1.4.0). Bump to versionCode 7 / versionName "1.4.1" only when the
batch is complete; never push to main with an old versionName (the workflow refuses the tag).

## Done on this branch
- Related grid under the watch screen is now a fresh catalogue query per video: same categories and
  tags, then the same performers, page picked at random per open, current video and watched items
  dropped, de-duplicated, capped at 24. The queue he came from stays as the "اللي من بعد" section.
  6 new unit tests (`RelatedPicksTest`), 58 in total.
- About screen: the "المصادر والحقوق" row, the provider paragraph and the terms link are gone.
- Catalogue HTTP client has its own hard ceilings (connect 6s, read 8s, call 9s).

## Backlog, in the order to build
1. Search fallback: when the catalogue search fails or comes back empty, the three sites' own
   search must answer before any error is shown; only all four failing is an error. The search
   repository already asks the catalogue and all three sites in parallel (`SearchRepository`), so
   the observed failure means all four came back empty or failed: check the site search path first.
2. Performance: cache the first page per section and paint it on open, refresh behind it; show
   results as each source answers instead of waiting for all; every call has a timeout (done for
   the catalogue client, still to do per source); images already load through Coil with a
   placeholder, confirm no synchronous work in the composable; move de-duplication off the main
   thread. Report the bottleneck and before/after cold-open timing.
3. Pull to refresh bypasses the cache everywhere: home, عربي, هنتاي, search, lists.
4. Infinite scroll everywhere: home, عربي, هنتاي, category pages, related lists, search. Prefetch
   before the bottom, de-duplicate, small loader row, quiet retry row on failure.
5. Home becomes a three-column grid (عربي and هنتاي too); the vertical pager stays only in فيديو.
6. Card preview (dwell + Wi-Fi gate), the item already planned for 1.4.1.
7. Light theme: check the search screen and the grids in light mode.
