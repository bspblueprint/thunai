# Voice

[Back to the README](../README.md)

How Thunai speaks and listens. All of it happens on the phone, but for two cases: the one named under "The voice", and [Google's speech to text](google-speech.md) on phones that have no engine for it.

## Speaking a question

Answers are read aloud while the model is still writing, starting with the first few words, by the phone's own voice, in English and Tamil. See [The voice](#the-voice). To speak your questions, tap the microphone; the words show while you speak, and it stops when you pause. Parakeet 110M (108 MB), run by [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), turns speech into text, in English, wherever [Google's speech to text](google-speech.md) can't.

## Live voice chat

Tap the robot next to the microphone and just talk. It listens, answers aloud while it writes, then listens again, hands-free, until you end it. The screen stays on for that time. A character shows whether it listens, thinks or speaks, and looks happy, puzzled or sorry with what is said. Tap it to cut in. Pick it under **Settings › Live character**: the robot, Poonai the cat, Kili the parrot, Yaanai the elephant or Aandhai the owl. There **Show feelings** can be switched off too. See `ui/Characters.kt` and `ui/Face.kt`.

## Tamil in the live chat

Speak Tamil, English or both, and Thunai answers in the same language. It hears which one you speak; the button next to End goes round Auto, தமிழ் and English. The Tamil part is a download of its own (502 MB), offered there and in Settings › Speech to text. The time, the date and opening an app work in Tamil without the model. Live prices, weather and news can so far only be asked for in English (what to buy with an amount, and a review of your shares, work in Tamil too), and Thunai says so instead of making a number up.

## The live chat in other apps

Leave Thunai, or tap the button on the right in the live chat, and the chat goes on. Your character floats, small, over the other app: tap it to come back, tap the red button to end the chat, or push it aside. Android hides it over its own settings, and asks once whether Thunai may show over other apps; without that, the chat goes on with its notification alone, which has an End button too. The microphone is on only from the live chat's beginning to its end. While another app plays a video, music or a game through the loudspeaker, or during a phone call, Thunai pauses instead of answering that. After 10 minutes without a word behind another app, the chat ends. See `TalkService.kt` and `ui/Bubble.kt`.

## The voice

Answers are read by the phone's own text-to-speech, in English and Tamil, with voices that work offline (`voice/PhoneVoice.kt`). Each sentence is read in its language. A sentence with any Tamil in it goes to the Tamil voice, which also reads English words. Settings › Voice lists each Tamil speaker of the phone once, with a Play button; the one picked there reads Tamil in Thunai, whatever the phone's own setting says. Without a pick, a woman's voice speaks. Android doesn't tell who is speaking, so that comes from the names of Google's voices and, for any other voice, from how high it sounds (`voice/TamilVoices.kt`). Google's engine has the same speaker as a voice for the phone and as one that needs the internet: Thunai uses the one on the phone, and shows the other, marked "Needs internet", only for a speaker the phone doesn't have. That one sends the Tamil it reads to its maker, so it speaks only when it was picked; without internet, the voice on the phone reads. If the Tamil voice isn't on the phone, Thunai says so and opens Android's screen for downloading it. The voices of earlier versions (Piper and Kokoro) are deleted from the phone at the first start.

`voice/SpokenText.kt` prepares the text: units become words ("50 ms", "100 MHz"), code is not read out, and no other word is left out. Names from U-Boot are said without their signs (`${kernel_addr_r}` is "kernel address r"), and the dash of an option is said ("i2cdetect dash l"). Raised numbers, which the voices skip, are said as words (`voice/SpokenPowers.kt`): "x²" is "x square", "(a+b)²" is "a plus b, the whole square", "10⁶" is "10 to the power 6", and "25 m²" is "25 square metres"; in a Tamil line, வர்க்கம் and கனம். Under an answer that was read aloud stands how long it took until the first word was heard.

## Speech to text

`voice/Voice.kt` runs [Parakeet 110M](https://huggingface.co/nvidia/parakeet-tdt_ctc-110m) (CC-BY-4.0) again and again while someone speaks, and [Silero VAD](https://github.com/snakers4/silero-vad) (MIT) finds the start and the end of the speech. It was picked by a test with 160 recordings of Indian English lectures ([NPTEL](https://github.com/AI4Bharat/NPTEL2020-Indian-English-Speech-Dataset), corrected by hand), on two threads:

| | words wrong | work for 1 s of speech, x86 | on an ARM server |
|---|---|---|---|
| Whisper base.en (before) | 15.2% | 0.125 s | 0.098 s |
| **Parakeet 110M** | 15.1% | 0.033 s | 0.019 s |
| Parakeet 0.6B v2 (660 MB) | 14.2% | 0.134 s | 0.058 s |
| Whisper small.en | 14.7% | 0.671 s | |
| Moonshine base v2 | 21.1% | 0.045 s | |
| Kroko streaming | 25.9% | 0.059 s | |
| NeMo streaming 480 ms | 30.5% | 0.158 s | |
| Moonshine tiny v2 | 41.2% | 0.028 s | |
| Zipformer streaming (2023-06-26) | 48.3% | 0.150 s | |

`voice/HeardText.kt` puts right what is usually misheard in this field, like "U Art" for UART. Add a line there for more.

### Tamil

[SraVaani 1.5](https://huggingface.co/ARTPARK-IISc/SraVaani-1.5) by ARTPARK at IISc (MIT), in an [8-bit form for sherpa-onnx](https://huggingface.co/SumanthBolle/SraVaani-1.5-sherpa-onnx-int8), hears the Tamil in the live chat (`voice/Tamil.kt`). It writes Tamil in Tamil letters and the English words in between in English letters, so its text also tells the language. Measured on an ARM server with two threads, on 420 Tamil recordings: read sentences ([FLEURS](https://huggingface.co/datasets/google/fleurs)) and spoken questions, some of them with noise ([SVQ](https://huggingface.co/datasets/google/mseb_svq)):

| | read, words / letters wrong | questions | noisy questions | work for 1 s of speech | size |
|---|---|---|---|---|---|
| **SraVaani 1.5, blank penalty 2** | 27.2 / 11.5% | 28.6 / 10.7% | 28.5 / 7.5% | 0.08 s | 502 MB |
| SraVaani 1.5 as it comes | 32.9 / 16.3% | 27.4 / 11.5% | 29.2 / 10.2% | 0.08 s | 502 MB |
| IndicConformer (Tamil letters only, also for English words) | 29.3 / 11.8% | 25.7 / 9.5% | 33.8 / 13.5% | 0.11 s | 138 MB |
| Whisper small | 72 to 83% of the words wrong | | | 0.4 s | |

Many of the "wrong" words are only written differently: Tamil joins words, and an English word can stand in either letters. What it really gets wrong most are years and long numbers. As the app uses it, with the first seconds and the end, it told the language right in 268 of 270 Tamil questions and in all 270 English ones; more than a third of the Tamil ones showed English words for about a second first. English still goes to Parakeet, which gets more of it right (15 to 18% of the words wrong, against 22 to 23%) and is four times as fast; that is why both are used.

Memory: as it comes, ONNX Runtime copies the model's 475 MB of weights and lays them out anew. `voice/SlimModel.kt` therefore writes a small file next to the model (3.4 MB, once) that only says where the weights stand in it, and they are read from there. Next to Gemma on the graphics chip there may be little memory left, so there are two ways to load it (`TamilRoom`), by what Android has free. Own memory of the process on an ARM server, with four threads:

| | loaded | during 5 s of speech | during 28 s | work for 5 s |
|---|---|---|---|---|
| as it comes, used until 1.0.127 | 710 MB | 811 MB | 1,301 MB, and kept | 0.27 s |
| **Quick**, with 1.2 GB or more free | 433 MB | 503 MB | about 700 MB | 0.27 s |
| **Small**, with less | 72 MB | 163 MB | 337 MB | 0.36 s |

Small leaves the weights in the file, where Android can take their pages back and read them again; that costs time when it happens. Its words were the same as before in all of 150 Tamil and 50 English recordings. How much is free on a phone next to Gemma differs; the self-test's report says it.
