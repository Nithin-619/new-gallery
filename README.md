# Smart Gallery (Android starter)

A private, on-device Android gallery starter for personal use. It includes a media grid, video playback, ML Kit face detection, and a GitHub Actions workflow that builds a debug APK.

## Current implementation status

- Photos and videos are read from Android MediaStore after permission is granted.
- Videos play in-app using AndroidX Media3.
- The People tab can scan up to 60 images and count detected faces locally using ML Kit.
- **Important limitation:** ML Kit face detection does not identify whether two faces belong to the same person. Automatic identity grouping, person albums, rename/merge/correction, favourites, hidden albums and trash are not implemented in this starter. They require a face-embedding recognition model, persistent database and additional UI. This project does not pretend face detection is identity recognition.
- Photos are not uploaded by this app.

## Build locally

Open this folder in Android Studio (Giraffe or newer), let Gradle sync, then run the `app` configuration on your Android phone. Or run:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Build with GitHub

1. Create a **private** repository on GitHub.
2. Upload the contents of this folder to the repository root.
3. Open **Actions** and run **Build Smart Gallery APK** (or push to `main`).
4. Download `smart-gallery-debug-apk` from the workflow run's Artifacts section.
5. Transfer the APK to your phone and install it. Android may ask you to allow installs from the app used to open the APK.

The workflow creates a debug APK for personal testing, not a Play Store release.
