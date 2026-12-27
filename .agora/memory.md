# Piantino – notes

- Piano app for kids, native Kotlin Android without libraries. Created 2026-12-27 on the base of **Findino** (user: not Pintino, "that's an old version"). `Comic.kt`, `Svg.kt`, `Screens.kt` come from there; German UI with Swiss spelling ("ss", no "ß"). Package `ch.piantino.app`.
- Build: `export ANDROID_HOME=/home/agora/Android/Sdk; ./gradlew testDebugUnitTest assembleDebug` (JDK 17). `-Pwav=/tmp/wav` writes a scale of every instrument (folder must exist).
- `Synth.kt` and `Music.kt` have no Android imports on purpose: the JVM tests use them. All sound is synthesized, no samples. The voice is Android's text-to-speech only.
- Songs must be in the public domain. A test checks bars and syllable counts.
- Emulator: AVD `agora-test` (phone, -port 5590) and `findino-shots` (tablet, -port 5580), headless with `-gpu swiftshader_indirect -no-audio`. After `adb root`: `am start -S -n ch.piantino.app/.SongActivity --es song duck --ei way 0|1|2`, `.QuizActivity --es quiz find|echo|high|read`, `.PlayActivity`. Set the age by writing shared_prefs/piantino.xml ("state" JSON). `settings put secure immersive_mode_confirmations confirmed` hides Android's full-screen hint. A freshly booted emulator needs a minute or two before screenshots are any good.
- Repository: git@github.com:TappinoApps/Piantino.git, branch `master`. A push builds the test APK and publishes it as a pre-release (`.github/workflows/android.yml`).
- Download page for the test APK: `.download/` (not in git), served by `python3 -m http.server 8437 --bind 0.0.0.0 --directory .download` at the project address. Copy a new APK there as `Piantino.apk` after building; restart the server when the environment was stopped.
