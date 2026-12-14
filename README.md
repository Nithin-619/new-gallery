# Smart Gallery 2.0

A private, on-device Android gallery built with Kotlin and Jetpack Compose.

## Included in this build
- Photos and videos loaded from Android MediaStore.
- Adaptive launcher icon using the Smart Gallery logo.
- Photo grid with image previews and favourite markers.
- Full-screen photo viewer with pinch-to-zoom, rotate-view, previous/next navigation and reset.
- Full-screen video playback with Media3 controls.
- Create personal albums and add photos to albums.
- Favourites collection.
- On-device ML Kit face detection with scan progress and detected-face count.
- No media upload or cloud account requirement.

## Current limitations
- Face detection is not person recognition: this build does not cluster the same person across images.
- Rotate is a viewer adjustment only; this build does not export edited copies or provide crop/colour filters.
- Albums and favourites are stored locally as media URI references. Removing/moving items from the Android device's storage is not implemented.
- Album management currently supports creating albums and adding photos; rename/delete album controls are not included yet.
- Android 14+ partial photo access can limit which media appears, depending on the permission the user grants.

## Build with GitHub Actions
1. Upload the contents of this folder to the root of a GitHub repository.
2. Open **Actions** and run **Build Smart Gallery APK**, or push to `main`.
3. Download the `smart-gallery-debug-apk` artifact from the workflow run.
4. Install `app-debug.apk` on your Android phone.

The workflow builds a debug APK for testing. It is not a signed Play Store release.
