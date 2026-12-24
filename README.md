# Androïde: French Gate for Android

The Android twin of the iPhone app in `pomme`. Instagram and YouTube stay closed until you finish a short French session, and the app also works purely for learning. No account, no internet access, no Google services, so it suits GrapheneOS.

Keep this repository private: the Greek Myths theme uses bought pictures whose licence hasn't been checked for sharing.

## Put it on the phone

1. Get `app-release.apk` onto the phone, for example with a USB cable, and tap it in the Files app. Allow installing from Files when asked.
2. Open French Gate and tap **Finish setting up blocking**. The steps are on that screen.
3. For French speech, install SherpaTTS from F-Droid, download a French voice in it, and choose it in Android's speech settings.

An update installs over the old version and keeps all progress, as long as it is built on the same Mac: the signing key is `~/.android/debug.keystore`. Without that file, the app must be removed first, which deletes the progress.

## Build it

Open this folder in Android Studio, or run:

```
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew :app:assembleRelease
```

The app is then `app/build/outputs/apk/release/app-release.apk`.

`tools/test.sh SERIAL...` runs all tests on the phones or emulators named (`adb devices` lists them). `PLAN.md` says what is built, how it differs from the iPhone, and what is untested.
