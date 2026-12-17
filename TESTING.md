# Tapwing 0.3.0 checks

## Reproducible checks

- Run `./test.sh` for 12 original grammar checks, five MiniLM examples, and 44 checks for command routing, search queries, selecting media and rejecting unrelated labels.
- Run `./voice-test.sh` on Linux x86_64 with a JDK for 13 wake and command sequences through the packaged English acoustic model. The replay driver uses Vosk desktop 0.3.45. Android uses Vosk 0.3.47.
- Run `sha256sum -c SHA256SUMS` to verify local model and Gradle wrapper files. The direct Linux build verifies the downloaded native dependencies.
- The supplied development APK was built through build.sh with Android Build Tools 35, API 35 and JDK 21. Checked signing using apksigner and ZIP alignment with zipalign. The separate Gradle build could not fetch its Gradle distribution in the test workspace. GitHub Actions has not been run.

## Offline voice fixtures

These synthetic test files contain public example phrases only. They are little-endian mono 16-bit 16 kHz PCM, synthesized with Piper en_US-lessac-medium. No voice data from the user was used. They are excluded from the APK. The exact transcripts may differ from the intended phrases, which is why the test asserts the resulting command. This small suite cannot measure false wakes or accuracy for a particular accent.

| File number | Utterance |
| --- | --- |
| 0 | Hey Tapwing |
| 1 | Hey Tapwing open YouTube search Mr Beast and play a video |
| 2 | Hey Tap Wing open Spotify and play a random song |
| 3 | Hey Tapwing play Blinding Lights on Spotify |
| 4 | Hey Tap Wing open YouTube |
| 5 | Play a random song on Spotify |
| 6 | Hey Tap Wing stop listening |
| 7 | Open Spotify and play Shape of You |
| 8 | Hey Tapwing open Spotify and play a song |
| 9 | Hey Tapwing, open YouTube and search Mr Beast and play a video |
| 10 | Hey Tapwing pause music |

File 5 is tested both alone, where it must be ignored, and after the isolated wake phrase. File 7 is tested after a separate wake phrase. Two additional cases check a timeout with silence and rejection of a command after the listening window closes.

## Physical device checklist

1. On a spare unlocked phone, enable Accessibility and start hands-free. Check the microphone indicator and Stop notification. Wait for model loading to finish.
2. Check that unrelated speech without the wake phrase has no effect. Try saying “Hey Tapwing” followed by “Open Clock”. Verify app launch with no additional Tapwing confirmation.
3. Test the media examples with signed-in YouTube and Spotify. Verify searches and playback separately. Stop a pending search by tapping the wing or switching apps. Do not grant unexpected permissions.
4. Confirm password fields are excluded. Check that tapping and typing via the panel require review. Cancel a preview by hiding the overlay.
5. Lock the screen and check that microphone access ends. Unlock and check that the foreground notification returns to the listening state. Test calling, music volume, headphone microphones, battery restrictions and noisy surroundings.
6. Stop the session through voice, notification and long press in separate trials. Confirm the microphone and overlay disappear. Revoke Accessibility in Settings after testing.

## Validation scope

The desktop checks use real model files. The audio fixtures above are synthetic. A separate private recording was also replayed locally through the desktop engine. The earlier build armed the decoder but discarded the request. This version routed the original sample to YouTube with the query mrbeast and playback requested. One of six variations with altered lead-in or volume produced a mistaken negation and was rejected. None of the private audio or video is included.

The Android APK was compiled and signature-checked. No on-device test of 0.3 has been run. Microphone sharing, startup after a lock, the test button, battery behavior, actual app handoff and playback still need physical device testing. Earlier emulator checks on 0.2 did not verify live playback.
