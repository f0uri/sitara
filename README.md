# Sitara

An 18+ video browser for Android. The catalogue and the player come from
[AdultEmbed](https://adultembed.com), a free public API; this app indexes nothing, hosts
nothing and rehosts nothing. It plays the provider's own player, with the provider's own ads,
because that is what keeps the API free and what its terms require.

Kotlin, Jetpack Compose, one module, no database, no analytics, no notifications.


## Release signing

Nothing that signs a release is in this repository. CI reads four repository secrets -
`RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` and
`RELEASE_KEY_PASSWORD` - decodes the keystore into the runner's temp directory, signs the APK, and
deletes the decoded file straight after the build. The certificate has not changed, so an update
still installs over the version before it.

A local release build signs from an untracked `keystore.properties` at the repo root:

```
storeFile=/absolute/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without those secrets or that file, `assembleRelease` produces an unsigned APK.

## What it does

- **Browse and search** AdultEmbed's catalogue (438,209 videos at the time of writing):
  orientation, categories, sort order, paging, and a search field.
- **Details** from the row that was tapped, so opening a video costs no request at all.
- **Play** through the provider's embed: `POST /api/videos/{id}/get-embed/` returns a signed
  player address that lives about two hours, and it is asked for on every play and never
  stored. The player page is a WebView; inside it the provider's own script trades a page
  nonce for a ninety-second, IP-bound token and hands the stream to its host.
- **Favourites and history** as two small JSON lists in the app's private preferences.

## What it deliberately does not do

- No stream extraction, no native player. The provider's terms forbid covering or replacing
  its player and its ads, so the player is theirs and it is shown as it is.
- No downloads, no background work, no notification channel, no sound anywhere in the app.
- No analytics, no crash reporting off the device, no accounts.

## Privacy and discretion

- **Discreet mode** (on by default) sets `FLAG_SECURE`: the recent-apps thumbnail shows the
  app's background instead of the last frame, and screenshots come out black.
- **A neutral launcher name** is a setting: an `activity-alias` with a plain label can replace
  the app's own name under the icon, so the home screen says nothing about what this is.
- Nothing is written outside the app's private storage, and neither cloud backup nor device
  transfer carries it to another phone.
- The only permission beyond internet is "install unknown apps", used by the in-app updater.

## The player, and the one device caveat

A WebView cannot be trusted to draw video on every device: Chromium's MSE path is documented to
render black frames with working audio on some MediaTek phones. The player screen therefore
always offers "open in browser", and choosing it is remembered. That is a browser tab on the
same provider page, not a different source.

## Building

Golden set: AGP 8.7.3, Gradle 8.9, JDK 17, compileSdk/targetSdk 35, minSdk 26.

```
./gradlew testReleaseUnitTest   # the gate: parsing, filters, formatters, player host rule
./gradlew assembleRelease
```

CI runs the tests, then lint, then builds and publishes the APK to this repository's releases
when `main` moves. The signing key is not in the repository: CI signs from repository secrets, so
every release is signed with the same certificate and an update installs over the previous version
instead of asking for an uninstall (see Release signing).

## Updates

The app checks this repository's latest GitHub release, refuses any download that is not https
on a GitHub host, and refuses an APK that is not this package signed by the installed app's
certificate before the installer is ever shown.

## Legal

18+ only. The app embeds a third-party player; the provider is responsible for the content it
indexes and for its record-keeping, and its terms put the responsibility for local legality on
whoever publishes it. Read them: <https://adultembed.com/terms/>.
