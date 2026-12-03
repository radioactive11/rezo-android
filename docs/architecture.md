# How the app is put together

Rezo for Android is a Kotlin + Jetpack Compose app. It does what
[Rezo for iPhone](https://github.com/radioactive11/rezo-ios) does, talking to the same server
(rezo-srv, `https://api.rezonance.in/api/v1`) and the same Clerk sign-in.

## Look

- **Android-native, Material 3.** Use Material 3's own components (`Scaffold`, `NavigationBar`,
  `TopAppBar`, `ModalBottomSheet`, `FilterChip`, `SearchBar`, `Snackbar`…) and Android layouts.
  Keep Rezo's content, colours and order of things from the design handoff, but not the iPhone's
  look (no Liquid Glass, no iPhone-style floating glass buttons).
- **Dark only.** True black background, Pulse orange (`#FF6A3D`) as the one accent. The colours
  are in `ui/theme/Palette.kt`; use `MaterialTheme.colorScheme` or `Palette`, never raw hex in a
  screen.
- **Type.** Geist (`res/font/geist.ttf`, a variable font: any weight 100–900) for display,
  headline and title styles. The phone's own font for body and label styles. Use
  `MaterialTheme.typography`, not ad-hoc font sizes, unless the design needs a one-off.
- **Icons.** Material Symbols, Rounded. Add the ones you need with `scripts/add-icon.sh name`
  (outline) or `scripts/add-icon.sh --filled name` (solid). They land in `res/drawable` as
  `ic_<name>.xml` / `ic_<name>_filled.xml`. Use `Icon(painterResource(R.drawable.ic_x), "Label")`.
  The handoff's icon tables name SF Symbols; pick the closest Material Symbol.
- **Android 8 and newer.** Features from newer Android versions go behind a version check with a
  simpler fallback for older phones.

## Folders (`app/src/main/java/com/radioactive11/rezo/`)

| Folder | What's in it |
|---|---|
| `RezoApplication.kt`, `AppGraph.kt` | Start-up, and the one place shared objects (API, sign-in, library, player) are created |
| `data/api/` | `ApiClient` (HTTP with the signed-in user's Clerk token) and `RezoApi` (one function per rezo-srv endpoint) |
| `data/model/` | The server's data shapes (`Track`, `Album`, `Artist`, `Playlist`…), ported from the iPhone app's `API/Models.swift` |
| `data/auth/` | Sign-in state and actions, on top of Clerk |
| `data/library/` | The user's likes, playlists and followed artists, shared by every screen |
| `player/` | The music engine: Media3 playback service, queue, autoplay, lyrics loading. No UI |
| `ui/theme/` | Colours, type, shapes, spacing |
| `ui/components/` | Pieces used by more than one screen (cover art, track rows, section headers, loading and error states…) |
| `ui/shell/` | The signed-in app frame: bottom navigation bar, mini player slot, the list of open screens (`Route`, `Navigator`) |
| `ui/login/`, `ui/home/`, `ui/search/`, `ui/artist/`, `ui/album/`, `ui/library/`, `ui/player/`, `ui/menus/` | One folder per area, holding that area's screens |

## How a screen is built

- `XScreen(...)`: the entry point the shell calls. Gets its `XViewModel` and passes plain state and
  callbacks down.
- `XContent(state, ...callbacks)`: draws everything, knows nothing about the network or
  ViewModels. This is what previews and screenshot tests render, with sample data.
- `XViewModel`: loads data through `AppGraph`, holds the screen's state as a `StateFlow`.
- Loading, empty and error states are part of every screen.
- Moving to another screen: `LocalNavigator.current.open(Route.Album(id))`, back with `.back()`.

## Text

User-facing text goes in string resources so the app can be translated, one file per area to
avoid clashes: `res/values/strings_home.xml`, `strings_player.xml`, and so on.

## Comments

Like the iPhone app: short comments in plain English that say why, for someone new to the code.

## Building

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"   # or any Java 17+
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
```

## Checking how a screen looks

No phone needed: tests in `app/src/test` can draw any composable to a PNG on the computer
(Robolectric stands in for Android 17, Roborazzi saves the picture). It's a Pixel 7-sized phone
(411 × 914dp, saved at 822 × 1828 pixels) in Rezo's theme, with the Geist font and the real icons.
Covers are made-up gradients, since there's no network.

1. Add a test with `ScreenshotRule` (in `app/src/test/.../screenshots/`, see `ShellScreenshots.kt`):

   ```kotlin
   @RunWith(RobolectricTestRunner::class)
   @GraphicsMode(GraphicsMode.Mode.NATIVE)
   class AlbumScreenshots {
       @get:Rule val screenshots = ScreenshotRule()

       @Test fun loaded() = screenshots.captureScreen("album_loaded") { AlbumContent(sampleAlbum, ...) }
   }
   ```

   Draw the `XContent` composable with sample data (not `XScreen`, which needs the server).
   `LocalNavigator` and `LocalToaster` work inside. One capture per test.

2. Run (with `JAVA_HOME` and `ANDROID_HOME` set as in Building):

   ```
   ./gradlew :app:recordRoborazziDebug --tests '*AlbumScreenshots*'
   ```

   Leave out `--tests` to run every test. The first run downloads Android 17 for Robolectric (about
   240 MB, once); after that a run takes under a minute.

3. The pictures are in `app/build/outputs/roborazzi/`, named after the capture (`album_loaded.png`).
   They aren't saved in git.
