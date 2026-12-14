# Pettagam Gallery — 3.0 foundation

Pettagam (பெட்டகம்) is being developed as an offline-first Android photo and video gallery. This source snapshot is the first 3.0 foundation pass, not a finished 3.0 release.

## Branding and appearance in this pass
- Pettagam Gallery app label and in-app Tamil/English branding.
- User-provided Pettagam emblem used in the app header and adaptive launcher icon.
- Light mode, Dark mode, and System default appearance selection, persisted locally.
- Existing gallery foundation retained while the 3.0 architecture is developed incrementally.

## Existing functionality retained
- Local photos and videos queried from Android MediaStore.
- Photo grid and full-screen viewer with zoom, rotate-view, previous/next navigation.
- Local video playback using AndroidX Media3.
- Basic local albums and favourites.
- On-device ML Kit face detection count (not person recognition).

## Not yet implemented in this pass
The full 3.0 specification (nested folder operations, safe trash/restore, person clustering, offline OCR and object search, non-destructive editors, encrypted vault, conversion/PDF and local sharing) is not claimed as complete. These features will be implemented in separately tested stages.

## Build
The GitHub Actions workflow builds a debug APK. A successful workflow run is required before treating this source snapshot as build-verified. The local assistant environment used to prepare this pass does not have the Android SDK or Gradle installed, so no local APK build is claimed.
