# Thunai

Thunai (Tamil for "companion") is an assistant for Android phones. Its AI runs on the phone itself, in English and Tamil: no account, no cloud AI, and no internet needed for most things.

[**Download the newest version**](https://github.com/bspblueprint/thunai/releases/latest)

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/pictures/live-chat-dark.webp"><img src="docs/pictures/live-chat-light.webp" width="160" alt="The live chat: the robot is speaking an answer about I2C buses, and its words are written below it."></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/pictures/chat-dark.webp"><img src="docs/pictures/chat-light.webp" width="160" alt="The chat: Thunai answers which command lists the I2C buses, then rewrites a sentence in professional English."></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/pictures/share-dark.webp"><img src="docs/pictures/share-light.webp" width="160" alt="A share's price, its chart over one year and its main figures."></picture>
  <picture><source media="(prefers-color-scheme: dark)" srcset="docs/pictures/maths-dark.webp"><img src="docs/pictures/maths-light.webp" width="160" alt="An equation with fractions, solved in five numbered steps, with the answer checked at the end."></picture>
</p>

*The live chat, a chat, a share and maths in steps. The prices in the pictures are made up.*

## What you can ask

Type it, tap the microphone, or tap the robot and just talk. In the live chat you can have a cat, a parrot, an elephant or an owl instead (**Settings › Live character**). The **?** at the top of the chat has examples: tap one to put it in the box, change it, and send it.

**Your day**

- "What's my day?" or "இன்னைக்கு என்ன மீட்டிங் இருக்கு"
- "Set an alarm for 6 AM" or "காலை 6 மணிக்கு அலாரம் வை", and "Turn off the 6 AM alarm"
- "Remind me to call the bank tomorrow at 5 PM"
- "Add milk to my shopping list"
- "Remember that the spare key is with Ravi", and weeks later "Who has the spare key?"

**English and Tamil**

- "What was wrong in what I just said?"
- "Let's practise English"
- "Make this professional: send me the file fast."
- "Translate to Tamil: The meeting is at 10 AM tomorrow."

**Maths and learning**

- "Solve x/3 + (x + 2)/4 = 5", explained step by step, each step with its reason
- "EMI for 5 lakh at 9% for 5 years"
- "Loan balance 6 lakh, 9%, EMI 25,000: principal and interest every month till it closes", shown as a table
- "Which Linux command lists the I2C buses?" (265 checked commands for Linux, U-Boot and GDB are built in)
- Questions about your own files: add text files, code or PDFs under **Notes** in the side menu

**Money**

- "1 gram 22 carat gold in Chennai"
- "ITC share price and fundamentals"
- "I want to invest 25,000 today" or "25 ஆயிரம் ரூபாய் முதலீடு செய்ய வேண்டும்"
- "Review my portfolio"
- "IT stocks with P/E below 25, sorted by dividend" or "sort my stocks by gain" (with a Tickertape account)

**The phone**

- "Open YouTube", "Torch on", "Call Ravi"
- "What is the processor in this mobile?"
- Hold the power button to talk, once you make Thunai the phone's assistant (**Settings › Assistant button**)

Alarms go into the phone's Clock app, and reminders into its Google calendar. For a call, Thunai opens the dialer and you press the call button. It buys and sells no shares, and what it says about them is not advice.

More examples: [Everyday things](docs/everyday.md) · [English and maths](docs/learning.md) · [Money](docs/money.md) · [Voice](docs/voice.md)

## Phones

- **Android 8 or newer**, with a 64-bit ARM processor.
- **Memory:** it was tried on two phones with 8 GB. Less than that wasn't tried.
- **Free storage:** about 3.3 GB for all downloads.

| | Pixel 9a | Realme X |
|---|---|---|
| First word after | 0.5 s, at most 1.8 s | 5.6 s, at most 17 s |
| Then writes | 15 words a second | 1.5 words a second |
| Reads photos | yes | no |

These are the middle values of the app's own self-test on 26 December 2026: version 1.0.133 on the Pixel (Android 17), 1.0.103 on the Realme (Android 11). What needs no AI, like alarms, lists and opening apps, is quick on both. Only a Pixel 9, 9a or 9 Pro reads photos.

## Install and update

1. On the phone, open the [newest version](https://github.com/bspblueprint/thunai/releases/latest) and tap **Thunai-1.0.….apk** (40 MB).
2. Open the downloaded file. Android may ask you to allow your browser to install apps.
3. Open Thunai and tap **Download**. The AI model is 2.6 GB, so Wi-Fi is best. The download goes on when you leave the app.
4. To speak, open **Settings › Speech to text** and download English (108 MB). Tamil for the live chat is a second download there (138 MB).

Thunai looks for new versions by itself; you find them in **Settings › About**. Your chats, notes and downloads stay. Don't uninstall Thunai to update it, because that deletes them.

## What is sent

**Stays on the phone:** your chats, notes, photos, lists, contacts and calendar. The AI never uses the internet.

**Is sent, only when a question needs it:** a few search words, such as a town, a company, or a city for the gold rate. They go to Wikipedia, Google News, Open-Meteo, Bhavflow, Yahoo Finance, Screener.in, MFapi.in or Frankfurter. The answer shows what was sent. You can switch this off in **Settings › Internet**.

**Your voice:** Google hears English and Thunai's own hears Tamil. On a Pixel your voice stays on the phone. On phones without a speech engine of Google's own, what you say in English goes to Google while Thunai listens and there is internet, because Google gets more words right. The live chat says so at its top. Switch it off in **Settings › Speech to text**, and Thunai's own hears you, as it does without internet. More in [Google's speech to text](docs/google-speech.md).

**Only if you choose it:**

- **A Tickertape account:** if you connect one, share searches and filters go there, with the amount that you want to invest.
- **A Tamil voice marked "Needs internet":** the Tamil it reads aloud goes to its maker.

A reminder is saved in your Google calendar, which your phone may sync with Google.

The whole list: [What is sent](docs/what-is-sent.md)

## What it can't do yet

- It is a small AI and makes mistakes, mostly on difficult subjects. Check what matters, above all about health, money and law.
- Weather, news and share prices are answered in English. Gold and silver rates, what to invest, and a review of your shares are answered in Tamil too.
- In spoken Tamil it often gets years and long numbers wrong.
- It can't read scanned PDFs.
- It doesn't wake up when you say its name.

## How it works

- [Models](docs/models.md): the AI model, speed, memory, "The command list" and the self-test
- [Voice](docs/voice.md): the voices, the live chat, "Speech to text" and "Tamil", with what was measured
- [Google's speech to text](docs/google-speech.md): who hears you on which phone, and what happens when it fails
- [Everyday things](docs/everyday.md): calendar, alarms, lists, notes, calls, the assistant button, the processor
- [English and maths](docs/learning.md): corrections, practice talks, maths step by step, sums
- [Money](docs/money.md): gold, shares, investing, the shares you own
- [Signing in at Tickertape](docs/sign-in.md): how it finishes while the browser is in front
- [What is sent](docs/what-is-sent.md): each service, and what it gets
- [Building](docs/building.md): tests, releases, signing, updates

## Build it yourself

You need JDK 17 and the Android SDK with NDK 27.2.12479018 and CMake 3.31.6.

```
git clone -b main https://github.com/bspblueprint/thunai
cd thunai
tools/get-libs.sh
./gradlew assembleRelease
```

The APK is then in `app/build/outputs/apk/release/`. It has another key than the released versions, so Android doesn't install it over one of them. More in [Building](docs/building.md).

## Licences

Thunai is made with:

- **Models:** Gemma 4 E2B by Google (Apache-2.0), Parakeet 110M by NVIDIA and Suno (CC-BY-4.0), IndicConformer Tamil by AI4Bharat (MIT), Silero VAD (MIT), Whisper (MIT)
- **Libraries:** llama.cpp (MIT), LiteRT-LM by Google (Apache-2.0), KleidiAI by Arm (Apache-2.0, BSD-3-Clause), sherpa-onnx (Apache-2.0), PdfBox-Android (Apache-2.0), Apache Commons Compress (Apache-2.0)
- **Only in test builds:** Shaderc, glslang and SPIRV-Tools (Apache-2.0, BSD and others), and a recording from FLEURS by Google (CC-BY-4.0)
