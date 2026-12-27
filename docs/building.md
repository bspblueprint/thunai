# Building

[Back to the README](../README.md)

How the app is built, tested and released.

GitHub Actions builds the APK for each pull request and each change to `main` (`.github/workflows/build.yml`). Builds of `main` are published as releases, signed with a permanent key that is locked with the `KEYSTORE_PASSWORD` secret (at least 16 characters). Builds of pull requests also run on two virtual phones with real models: one with Android 11, and one with Android 15 that takes itself for a Pixel 9. Two more, with Android 11 and 16, [sign in](sign-in.md) with their real browser. The pull request's APK, "Thunai test" with the number of the pull request, installs beside the released app and has its own chats and models. On a Pixel 9 it has a speed test under Settings › About, which starts only when it is asked for. It compares every way to answer, and says on which cores and at which clock the phone really worked.

## Updates in the app

Thunai updates itself from this project's GitHub releases. Android asks before it installs. A downloaded version stays on the phone until it is installed: if Android's question is missed or cancelled, Settings › About installs it without a second download, also after a restart (`update/KeptUpdate.kt`). Its size, checksum and signature are checked before each try, and a newer version is offered in its place.

## Everyday questions as a test

`app/src/androidTest/assets/questions.tsv` holds about 700 questions for every feature, as people type and say them: short and long, with slips and mistakes, in English, Tamil and both, follow-ups, and look-alikes that must not set a feature off. `EveryQuestionOnPhoneTest` sends all of them through the same steps as a question in the app, on both virtual phones. It checks what the app answers by itself, and that it leaves the rest to the model. Gemma's own answers aren't in it: they take a server half an hour, and a phone longer.

When Thunai gets something wrong, add the question there first, with what must be in the answer. The columns are explained at the top of the file.

## Adding to it

- **A command** for Linux, U-Boot or GDB: one line in `app/src/main/assets/commands.tsv`, see [The command list](models.md#the-command-list).
- **A company** by the name people say: one line in `web/Companies.kt`, see [Money](money.md).
- **A word that the microphone gets wrong:** one line in `voice/HeardText.kt`, see [Speech to text](voice.md#speech-to-text).
- **A word for finding notes in both languages:** one line in `notes/NoteWords.kt`, see [What you ask it to remember](everyday.md#what-you-ask-it-to-remember).

The code is in `app/src/main/java/com/bspblueprint/aihelper/`, and the file names on these pages count from there. Where a comment in the code says "see … in the README", the page with that heading is meant.
