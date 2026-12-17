# Tapwing for Android • 0.3

The offline speech model is stored in two parts in `models/`. Gradle, `build.sh` and `voice-test.sh` reassemble and verify the model automatically. On Linux you can also run `bash restore-speech.sh && sha256sum -c SHA256SUMS`.
An independent, Apache-2.0-licensed voice and text assistant inspired by the public description of [Skydive](https://openai.com/index/meet-skydive/). Requires Android 8+ and a working microphone for hands-free mode. Designed for English. No account, API keys or root needed for Tapwing. YouTube and Spotify handle their own accounts and connectivity.

## Install and start

1. This build uses a new local test key. Download the new APK first. Remove any earlier Tapwing test version before installing 0.3. Removing the app clears its local state and permissions. If you are building the app yourself, keep your signing key to install future updates in place.
2. Open Tapwing, choose **Set up screen controls** and read the Android Accessibility disclosure. If you trust the APK, enable Tapwing in Accessibility → Downloaded apps. On some Redmi phones Android shows a restriction. The per-app **Allow restricted settings** switch may appear under App info → Advanced settings. See [Android Help](https://support.google.com/android/answer/12623953) before granting this powerful access. You may need to repeat this once after reinstalling.
3. Return to Tapwing and tap **Start hands-free**. Grant microphone and notification access when prompted. Wait until the app or notification says **Say “Hey Tapwing”**. The first run extracts the English model into private app storage.
4. Say “Hey Tapwing” and a short command. You can say both together or pause after the wake phrase, then give the whole instruction in one breath. Speech is decoded locally. If a name comes out wrong, tap the wing and type the command, then press **Run**.
5. Say **Hey Tapwing, stop listening**, long-press the wing, or use **Stop session** in the notification. This ends the session. Revoke permissions in Android settings to remove the grants.

## If the phone stays on the home screen

While a session is running, tap **Test YouTube · Play MrBeast**. It runs the same YouTube action without speech recognition. It can start real playback. If that works, try saying “Hey Tapwing, open YouTube and search MrBeast and play a video” in a single request. Look for the YouTube query message after the Listening message. If the search opens but nothing plays, check the results and choose one manually. If the phone never switches apps even with the test button, check that YouTube is installed, enabled and signed in.

## Commands

| After “Hey Tapwing” | Behavior |
| --- | --- |
| Open YouTube, search MrBeast and play a video | Opens YouTube search and attempts one tap on a visible, relevant video result |
| Search MrBeast on YouTube | Opens results without selecting a video |
| Open Spotify and play a random song | Picks from 16 built-in songs, then requests playback |
| Play Shape of You on Spotify | Sends the named song to Spotify |
| Pause music / Resume / Next song / Previous song | Sends a media key to the active player |
| Open Clock / Open YouTube / Open Spotify | Opens an installed app by name. Some protected apps require review |
| Go back / Go home / Scroll down / Scroll up | Performs one navigation or scroll operation |
| Stop listening | Ends the entire session |

**Use floating wing only** starts without the always-on microphone. Manual voice uses Android’s speech provider, which may process audio online. The floating panel also supports “Tap Search”, “Type Hello” and “Change my picture”. These manual actions still require review. The last example uses the MiniLM model to rank visible labels. Typing replaces the selected field. Test it on **Try the practice screen**.

## Limits and privacy

- Hands-free mode listens while your phone is unlocked. The session pauses on lock and is designed to resume on unlock while the service survives. It cannot wake or unlock a locked phone. Reopen the app and start again after reboot, force-stop or if Android closes the process. Competing microphone users, battery limits and noisy speakers may interfere.
- The wake detector uses a small grammar and a rolling two-second memory buffer. After a wake candidate, it uses a general decoder plus a second, constrained media vocabulary for up to ten seconds. The limited vocabulary helps with MrBeast and random Spotify requests. Other titles rely on general English dictation. A brief on-screen message displays requested media searches. There is no speaker authentication. Another person, video or recording could trigger an action. Stop before private conversations and sensitive tasks. Continuous listening uses battery.
- Accessibility has broad access to visible information and app controls. The service runs fixed commands only. It does not read event text, save a command log, upload audio, take screenshots, click through permissions or perform arbitrary voice-directed screen taps. The app itself has no INTERNET permission. Media apps get your requested search terms. Keyboard and system speech providers have their own policies.
- Media commands use installed Android apps, Android intents and English result labels. YouTube may change its layout. The app looks for video metadata and words from your query, with exclusions for common ads and subscription controls. These rules are imperfect. The closest video can be about the creator rather than uploaded by that channel.
- Spotify is asked to play the title using Android media search. If unsupported, Tapwing tries the Spotify search link and checks visible track rows. The fallback after an accepted playback request only runs if Spotify is foreground and Android reports no music after a short wait. Free-tier limits, existing playback, sign-in prompts, region and app version can affect results. Pick a result manually if the provider leaves a search open. There is no automatic subscription, purchase or sign-in.
- This prototype has no cloud agent or general-purpose planning. Google Play distribution requires a separate policy review. See [Google Play Accessibility guidance](https://support.google.com/googleplay/android-developer/answer/10964491).

## Build and test

Open in Android Studio with JDK 17 and Android SDK Platform 35. Run the app module or use the included Gradle 8.9 wrapper with `./gradlew :app:assembleDebug`. The output is under `app/build/outputs/apk/debug/`. A GitHub Actions workflow is included. Build dependencies require network access.

The tested Linux build uses JDK 21, Build Tools 35.0.0, Android SDK Platform 35, curl, unzip and zip. Set ANDROID_HOME to your SDK directory. In a fresh checkout run `sha256sum -c SHA256SUMS` followed by `./build.sh`. This verifies the Android dependencies, builds with aapt2, javac and D8, aligns and signs `out/Tapwing.apk`. The automatically generated test key is only for local use. Release builds need your own private signing configuration.

Run `./test.sh` for command parsing, media filters and the real MiniLM model. Run `./voice-test.sh` on Linux x86_64 for synthetic PCM replays through Vosk. See TESTING.md. Third-party credits are in NOTICE and app/src/main/assets/notices. The original project code is covered by LICENSE.
