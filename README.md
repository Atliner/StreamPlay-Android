# StreamPlay Android

A fast Android stream player that accepts a direct video URL, starts playback quickly, detects embedded audio/subtitle tracks, and lets the user switch tracks inside the player.

Repository: <https://github.com/Atliner/StreamPlay-Android>

## Features

- Direct URL playback for common stream/video formats:
  - MP4/MKV/progressive files supported by Android + Media3
  - HLS `.m3u8`
  - MPEG-DASH `.mpd`
  - SmoothStreaming `.ism`/manifest URLs
  - RTSP streams
- Fast start buffering profile using Media3/ExoPlayer.
- Automatic track detection after stream preparation.
- Audio track selector shown in the UI.
- Subtitle selector shown in the UI, including an explicit “off” option.
- Share/open URL support from Android browsers and apps.
- Fullscreen landscape mode.
- FFmpeg audio extension dependency included for wider audio codec coverage where available.
- GitHub Actions workflow builds a release APK and uploads it to GitHub artifacts.

## How to use

1. Open the app.
2. Paste a direct video URL.
3. Tap **Play now**.
4. Wait until the stream is ready. Audio and subtitle tracks appear in the two selectors.
5. Choose the preferred audio track or subtitle track.

## Build locally

Requirements:

- JDK 17
- Android SDK with API 35
- Gradle 8.9+

```bash
gradle assembleDebug
```

Release build:

```bash
keytool -genkeypair \
  -v \
  -keystore app/debug-release.keystore \
  -alias streamplay \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storepass streamplay \
  -keypass streamplay \
  -dname "CN=StreamPlay CI, OU=Android, O=Atliner, L=Tehran, S=Tehran, C=IR"

gradle assembleRelease
```

The APK is generated at:

```text
app/build/outputs/apk/release/app-release.apk
```

## APK in GitHub

Every push to `main` runs `.github/workflows/android-apk.yml` and uploads the APK as a GitHub Actions artifact named:

```text
StreamPlay-release-apk
```

To get a permanent release APK:

```bash
git tag v1.0.0
git push origin v1.0.0
```

The workflow will attach `StreamPlay-release.apk` to the GitHub Release.

## Notes

This project uses Media3/ExoPlayer as the playback engine. It does not claim to replace every VLC desktop feature, but it is built for one job: fast direct-link playback with visible audio and subtitle selection on Android.
