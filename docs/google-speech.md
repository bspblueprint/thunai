# Google's speech to text

[Back to the README](../README.md)

Thunai's own speech to text (Parakeet, and IndicConformer for Tamil) works on every phone without internet, but it gets names and short commands wrong more often than Google's does. So **Google's hears English** first where the phone has one that suits, with Thunai's own as the backup, and **Thunai's own hears Tamil**. This goes for the microphone in the chat, the live chat, its bubble over other apps, the assistant button and English practice. **Settings › Speech to text › Who hears you** says which one it is, and can switch Google's off.

| Phone | Who hears | Where your voice goes |
|---|---|---|
| Android 13 or newer with a speech engine on the phone that has no internet, such as a Pixel | English: Google's engine on the phone. Tamil: Thunai's own. | Nowhere. It stays on the phone. |
| Others with the Google app, **with internet** | English: Google's app. Tamil: Thunai's own. | English goes **to Google**, over the internet, while Thunai listens. Tamil stays on the phone. |
| Others, without internet | Thunai's own | Nowhere |
| No Google app, or "Only Thunai's own" is picked | Thunai's own | Nowhere |

A Pixel never sends the voice out, also when its engine is missing. Thunai checks that the app of the engine on the phone has no permission for the internet, and otherwise doesn't use it. Google has another engine, "Speech Recognition & Synthesis" (`com.google.android.tts`), that sends the voice out when a language isn't on the phone, even though it is offered as one for the phone. This was seen on Android 15, so Thunai doesn't use that one on a Pixel. While the voice does go out, the live chat says "Google hears you, online" at its top, and the chat says it while it listens.

## Who heard you

In the live chat, a small line under your words says who turned them into text: "Heard by Google, on this phone", "Heard by Google, online" or "Heard by Thunai's own", with the reason where Google's should have heard them and didn't (no English for it yet, no internet, Google's error). If only Google's English is missing, a button under it gets it. When a sentence comes out wrong, that line says which of the two got it wrong.

## On the phone

Thunai records as before, finds the beginning and the end of the speech itself, and passes the same sound to Google's engine (`Following` in `voice/Google.kt`, with Android's `EXTRA_AUDIO_SOURCE`). If that engine fails, is too slow (2.5 seconds after the end) or makes out nothing, Thunai's own hears the whole question from the same recording, so nothing has to be said twice. After three failures in a row it is left alone for ten minutes. It is also given the names of the installed apps, as words that are likely.

English (India) is taken if the phone has it, or else another English. If it isn't there, Settings offers to get it.

## Google's app, over the internet

There the Google app has to use the microphone itself, so Thunai can't hear along. When the internet breaks off, Thunai's own goes on from there and keeps the words that had already come. Only if the speaker had finished and nothing had come does it ask to say it again. For a minute after that Thunai's own hears.

- The app has to be told the language before it listens, and Thunai can't hear along. In the live chat, **Auto therefore means English** while Google hears. Tap the button once, to தமிழ், and Thunai's own hears on the phone; nothing is sent to Google then. Without internet, Auto tells the two apart as before.
- It stops listening after about five seconds of silence, and may make a sound each time it begins. After three silences in a row, Thunai's own waits for the next words, without a sound.
- Names of apps and contacts are not sent to it.

## Names

Both give several readings of a sentence. `voice/Likely.kt` takes the one that names an app or a contact there is ("call Amma", not "call Amar"). This happens on the phone. An app's name that only sounds right ("cloud duet") opens the app; one that is further off ("clone duet") is asked about first.

## Tests

`GoogleOnPhoneTest` runs it through Android's own `SpeechRecognizer` on virtual phones with Android 11 and 15, with `StandInSpeech` in the place of Google's: what gets there, what comes back, and what happens when it fails. A virtual phone can't get the language for the engine on the phone, so only a real Pixel shows how well that one hears.

Google's app was tried on a virtual phone with Android 11, with seven sentences spoken by a computer voice into its microphone. Its first reading was right in three, as was Thunai's own. In two more, "Call Amma" and "Torch on", the right words were among its other readings, where `Likely.kt` finds them; Thunai's own made "Cool Emma" and "Talch on" of these. "Open Claude Duet" was wrong in both. A person at a real microphone will get other numbers.
