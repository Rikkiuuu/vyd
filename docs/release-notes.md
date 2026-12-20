## Vyd 0.1.1-Testing

An early test build. Things will break, so please tell me what does. Needs Android 10 or newer.

### New features added since 0.0.1-Testing

- **Preview before downloading.** The title, length, resolution and rough file size show up before anything starts.
- **Play in the app.** Videos and audio open in a built-in player, with thumbnails for both.
- **Cut a part.** Pick a start and an end and save the clip as a new file.
- **Share and find the file.** Send a download to any app, or open its folder from the carousel.
- **A real queue.** Pause and resume, choose how many downloads run at once, and Vyd retries by itself when the connection comes back.
- **Background downloads.** A notification with progress keeps downloads alive when you leave the app.
- **History.** Finished downloads are kept between launches.
- **YouTube Music links** are cleaned up before downloading, and a failed download now has a Details button with the real error.
- **New look.** The Vyd icon, spring and morph animations, a swipeable carousel, pull to refresh, and a flashing placeholder while a thumbnail loads.
- **Smaller release APKs**, and the app is now under the MIT license.

### Fixes

- Fixed a build error in the player screen.
- Removed a build warning about native libraries.

### Which file to download

| File | For |
| --- | --- |
| `arm64-v8a` | Almost every phone made in the last several years. Start here. |
| `armeabi-v7a` | Old 32-bit phones |
| `x86_64` | Emulators |

Each CPU type comes as a `release` file and a `debug` file. Use **release**, it is smaller. Use **debug** only if release crashes, and attach what you find to a bug report.

### Good to know

- Pausing does not survive closing the app. A paused download starts over after a restart.
- Cutting a video does not re-encode it, so a clip can start a moment before the point you picked.
- Vyd does not update itself yet. To update, install the newer APK over this one.
- Found a bug? [Open an issue](https://github.com/rikkiuuu/vyd/issues) and say which file you installed and what phone you have.
