<p align="center">
  <img src="docs/icon.png" width="120" alt="Rezo app icon">
</p>

<h1 align="center">Rezo for Android</h1>

<p align="center"><b>All the music. None of the ads. Every song at 320 kbps.</b></p>

<p align="center">
  The Android app for <a href="https://rezonance.in">Rezo</a>. Sign in with Google or Discord.
</p>

> [!CAUTION]
> **This repo's [Releases](https://github.com/radioactive11/rezo-android/releases) page is the only
> place I publish Rezo for Android.** Don't trust a copy from anywhere else: other websites, APK
> sites, app stores, or links shared in chats and groups. A changed copy could steal your account.

<p align="center">
  <img src="docs/screenshots/artist.jpg" height="420" alt="An artist page">
  <img src="docs/screenshots/now-playing.jpg" height="420" alt="Now Playing screen">
  <img src="docs/screenshots/home.jpg" height="420" alt="Home with your artists and what's trending">
  <img src="docs/screenshots/now-playing-cover.jpg" height="420" alt="Now Playing with a full-screen album cover">
</p>

## What it does

- **Play anything:** search songs, albums and artists, or browse by genre.
- **Lyrics that follow the song:** synced line by line (word by word when the song has it), on the
  Now Playing screen.
- **Moving album covers** on Now Playing and Home.
- **Playlists with friends:** share an invite link and friends can add songs too.
- **Your library:** liked songs, your playlists and the artists you follow.
- **Artist and album pages:** top songs, albums and similar artists.
- **Keeps playing:** when your queue ends, Rezo plays similar music. Or start a radio from any song
  or artist.
- **Your queue:** reorder it, and see the songs you played earlier.
- **Opens from the web player:** "Open in the Rezo app" on rezonance.in takes you to the same
  song, album, artist or playlist in the app, and playlist invite links join the playlist.
- **Sleep timer, and controls in the notification and on the lock screen.**
- **Long-press anything** for quick actions.

## Install it (no Play Store needed)

Rezo isn't on the Play Store. You install the app file yourself.

1. On your phone, download
   [`Rezo.apk`](https://github.com/radioactive11/rezo-android/releases/latest/download/Rezo.apk)
   from the [latest release](https://github.com/radioactive11/rezo-android/releases/latest).
2. Open the file. Android asks you to allow installing apps from your browser: allow it, then tap
   **Install**.
3. If Google Play Protect warns you (Rezo isn't from the Play Store), tap **More details** →
   **Install anyway**.
4. Open Rezo and sign in with Google or Discord.

To get updates automatically, install [Obtainium](https://github.com/ImranR98/Obtainium) and add
this address:

```
https://github.com/radioactive11/rezo-android
```

Or download the new `Rezo.apk` from Releases and install it over the old one. You stay signed in.

You need:

- A phone with Android 8.0 or newer.
- A Google or Discord account (to sign in).

Good to know:

- Android only installs an update when it was signed with the same key as the copy on your phone.
  So a changed copy from somewhere else can't replace the real one quietly: Android refuses it.
- If you built Rezo yourself, uninstall that copy before installing one from Releases (it was
  signed with a different key).

## Report a problem

Open an issue on the [Issues](https://github.com/radioactive11/rezo-android/issues) page. Say what
you did, what happened, your phone model and Android version, and which Rezo release you installed.

Issues are welcome for bugs and ideas. Pull requests aren't accepted.

## Build it yourself

You need [Android Studio](https://developer.android.com/studio). It comes with Java and the Android
SDK.

1. Open this folder in Android Studio and wait for it to finish setting up.
2. On your phone, turn on **Developer options** and **USB debugging** (the menus differ by phone
   maker), then connect it by cable. Or use one of Android Studio's emulators.
3. Pick your phone at the top and press Run.

To make the install file: `scripts/build-apk.sh`. It writes `build/apk/Rezo.apk`, signed with your
computer's own debug key. It installs on your phone but can't update a copy from Releases.

Signing in on a copy you build:

- **Discord** works.
- **Google** only works on copies signed with a key registered in the Google Cloud project behind
  Rezo's Google sign-in (the copies on Releases are). It uses Android's own account picker, which
  checks the app's signing key.

After Google or Discord, sign-in returns to the app at `clerk://com.radioactive11.rezo.callback`
(see `data/auth/Auth.kt`). That address has to be on the Clerk instance's allowlist.

The tests (including screenshot tests of the screens) run on your computer:
`./gradlew :app:testDebugUnitTest`. How the code is laid out: [`docs/architecture.md`](docs/architecture.md).

## Make a release

### Once: make the release key

Every release must be signed with the same key. A phone only installs an update when it was signed
with the same key as the copy already on it. **If the key is lost, nobody can update: they have to
uninstall Rezo and install it again.** Keep the key file and its password in a password manager,
and never put them in this repo.

1. Make the key (`keytool` comes with Java). Pick a strong password when it asks:

   ```
   keytool -genkeypair -v -keystore rezo-release.jks -alias rezo -keyalg RSA -keysize 4096 -validity 36500
   ```

2. Give it to GitHub as repo secrets, with the [GitHub CLI](https://cli.github.com). Each command
   asks for the value; the password goes in both password secrets (`keytool` uses one password for
   both):

   ```
   base64 -i rezo-release.jks | gh secret set REZO_KEYSTORE_BASE64
   gh secret set REZO_KEYSTORE_PASSWORD
   gh secret set REZO_KEY_ALIAS --body rezo
   gh secret set REZO_KEY_PASSWORD
   ```

3. Register the key for Google sign-in. Without this, Google sign-in fails on every copy from
   Releases.
   1. Get the key's SHA-1 fingerprint:

      ```
      keytool -list -v -keystore rezo-release.jks -alias rezo
      ```

   2. In the [Google Cloud console](https://console.cloud.google.com/apis/credentials), open the
      project with Clerk's Google sign-in client. Choose **Create credentials** → **OAuth client
      ID** → **Android**, with package name `com.radioactive11.rezo` and that SHA-1.

### Each release

Push a version tag:

```
git tag v1.0.0
git push origin v1.0.0
```

GitHub Actions (`.github/workflows/release.yml`) builds `Rezo.apk`, signs it with the release key
and publishes it on the Releases page. Obtainium picks up the new version from there.

## License

- The app's code: [GNU GPL v3](LICENSE). You can use and change it, but copies you hand out must
  stay open source under the same license.
- Font (Geist): SIL Open Font License 1.1, see
  [`app/src/main/assets/licenses/Geist-OFL.txt`](app/src/main/assets/licenses/Geist-OFL.txt).
- Code packages: Clerk Android SDK (MIT); AndroidX, Jetpack Compose and Media3 (Google), Kotlin
  coroutines and serialization (JetBrains), OkHttp (Square) and Coil (Apache License 2.0). See
  [`app/src/main/assets/licenses/ThirdPartyLicenses.txt`](app/src/main/assets/licenses/ThirdPartyLicenses.txt).
