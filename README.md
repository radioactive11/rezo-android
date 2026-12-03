<p align="center">
  <img src="docs/icon.png" width="120" alt="Rezo app icon">
</p>

<h1 align="center">Rezo for Android</h1>

<p align="center"><b>All the music. None of the ads. Every song at 320 kbps.</b></p>

<p align="center">
  The Android app for <a href="https://rezonance.in">Rezo</a>.
</p>

> **Early days.** This app is just getting started and doesn't play music yet. The plan is to match
> [Rezo for iPhone](https://github.com/radioactive11/rezo-ios).

## What it will do

- **Play anything:** search songs, albums and artists, or browse by genre.
- **Lyrics that follow the song:** synced word by word, on the Now Playing screen.
- **Lyric cards:** pick up to 4 lines, choose a style, then share the image or save it.
- **Playlists with friends:** share an invite link and friends can add songs too.
- **Your library:** liked songs, your playlists and the artists you follow.
- **Artist and album pages:** top songs, albums and similar artists.
- **Keeps playing:** when your queue ends, Rezo plays similar music.
- **Lock screen and notification controls.**
- **Long-press anything** for quick actions.

## Install it

There's no release yet. Once there is:

1. On your phone, open [Releases](https://github.com/radioactive11/rezo-android/releases) and
   download `Rezo.apk`.
2. Open the file. Android asks you to allow installing apps from your browser: allow it, then tap
   **Install**.
3. Open Rezo and sign in with Google or Discord.

To get updates automatically, install [Obtainium](https://github.com/ImranR98/Obtainium) and add
this address:

```
https://github.com/radioactive11/rezo-android
```

You need:

- A phone with Android 8.0 or newer.
- A Google or Discord account (to sign in).

Good to know:

- Only install Rezo from this repo's Releases page. A changed copy from somewhere else could steal
  your sign-in. Android won't install a copy signed by someone else over the real one.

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
- Code packages (AndroidX and Jetpack Compose, from Google): Apache License 2.0.
