# Models

[Back to the README](../README.md)

Which AI models answer, how they are kept fast, and how they are tested.

## The model

Thunai answers with one model, Gemma 4 E2B by Google (4-bit, 2.6 GB, thinking off), run by [llama.cpp](https://github.com/ggml-org/llama.cpp) on the phone's processor. On a Pixel 9 it runs in Google's engine, see [below](#pixel-9-phones). It is downloaded once from Hugging Face, loaded in the background when the app opens, and stays loaded. No API keys and no cloud AI. If it doesn't fit in the phone's memory, Thunai says so and can try again.

LFM2.5 350M, a second, small model, did the short rewordings until the end of December 2026. Gemma does them now, see [Short rewordings](#short-rewordings). The app deletes its file (229 MB) by itself.

Qwen3.5 2B, which answered until version 1.0.96, was taken out for now. Someone who has only that is asked to download Gemma once; the old file stays until its owner deletes it, in the chat or in Settings › Models. To bring it back, put its `ModelChoice` from the Git history (`git log -S"val QWEN" -- "*Models.kt"`) into `llm/Models.kt` with `noThink = true`, and add it to `Models.all`: Settings then offers the choice again.

The model is downloaded over several connections at once (8), shown as parts in the bar. The download goes on with the screen off, waits when the network is gone, and continues from where it was after the app was closed. The finished file is checked against Hugging Face's checksum.

Each answer shows which model wrote it, also in chats from the time of the older ones.

## What answers

1. Plain rules (`phone/AppNames.kt`, `phone/PhoneFacts.kt`, `phone/ProcessorTalk.kt`, `web/WebQuestion.kt`) do apps, time, date, the processor, weather and prices at once, without the model, and `daily/` the small things of a day.
2. Gemma answers everything else.

`app/src/test/resources/routes.tsv` holds 184 daily questions with where they belong: RULE, SMALL for one short sentence to correct or reword, or BIG for everything else.

## Short rewordings

"Reword this: ...", "Make this shorter: ..." or "Another way to say ..." with one short sentence gets one sentence back, not a list to choose from: `english/Reword.kt` recognises such a request by rules, and one line goes with it that asks for the sentence only. Nothing is looked up for it. "Correct my English: ..." is [checked](learning.md) instead.

Measured on an ARM server with the same model files, 22 requests to choose the line with and 28 kept for the end, judged by reading them:

| | right English, same meaning | of the 28 kept for the end |
|---|---|---|
| LFM2.5, as it was in the app | 30 of 50 | 17 of 28 |
| Gemma, llama.cpp | 48 of 50 | 27 of 28 |
| Gemma, Google's engine | 49 of 50 | 27 of 28 |

Without that line, Gemma answered 7 to 9 of the 22 with a list or an explanation; with it, none. LFM2.5 turned "I am busy so I will call later" into "I'm available and will call later". What Gemma still got wrong: "You are late again" in a nicer way became an apology. And of 18 short sentences that were right already, like "I will call you tomorrow", 2 or 3 came back unchanged. Lines that forbid that changed the meaning more often, so it stayed as it is.

## Speed

- **On the processor:** on every phone but a Pixel 9 all answers come from the processor. Nothing looks for a graphics chip there.
- **Finds its own best speed:** once, while the app is open and idle, Thunai measures the thread counts that fit the phone, with and without tying them to the fast cores, and keeps the fastest for reading and for writing. Settings › Advanced shows the speed before and after. A question ends a measurement at once.
- **Arm's routines:** on phones, llama.cpp is built with [KleidiAI](https://github.com/ARM-software/kleidiai), which newer processors use.
- **Fast cores only:** until it has measured, Thunai answers on as many threads as the phone has fast cores (2 on a Realme X, 4 on a Pixel 9a). Settings › Advanced can change the number.
- **Quick to start:** the model reads its short instructions once; later starts take that over from a small file. Opening apps, the time and live numbers work while it is still being loaded.
- **Stays loaded:** a quiet notification keeps the model in memory while another app is in front, so that Android doesn't end Thunai. Its button frees the memory, swiping Thunai away closes it, and it can be switched off in Settings › Models.

## Pixel 9 phones

Only on a Pixel 9, 9a or 9 Pro, which have the Tensor G4 chip.

- **The graphics chip, or the processor: your choice** in Settings › Models. Gemma 4 E2B runs in [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM), Google's own engine, and starts on the graphics chip with guessing ahead (speculative decoding). That is fixed and not looked for on each phone. A Pixel 9a measured, in words a second and seconds to the first word: graphics chip with guessing ahead 18.7 and 0.3, graphics chip 13 and 0.3, processor with guessing ahead 11.2 and 1.2, processor 8.8 and 1.2.
- **Nothing is tested by itself.** Earlier versions tried each way while it was idle, and began again whenever it was interrupted.
- **When the graphics chip fails** to load, in an answer, or ends the app twice, the processor answers from then on, the same question included. Settings says why and can try the chip again. If it fails only with a photo, only chats with a photo go to the processor. If the processor can't run Google's engine either, Thunai asks for the form of Gemma that llama.cpp runs.
- **Asks Android for full speed** while an answer is written (its performance hints).
- **Reads photos** from the camera and the gallery with the same Gemma 4. The part that looks at photos works on the processor and is loaded with the first photo. Photos are kept as small copies in the app and go with their chat.

Other phones don't use any of this. The code is `llm/Tensor.kt`, `llm/Way.kt`, `llm/Lite.kt` and `WayTrial.kt`.

## Memory for Gemma

On every phone but a Pixel 9, llama.cpp runs Gemma on the processor. For that it lays the weights out anew. Until version 1.0.133 it first brought the whole file into memory and then made the new layout beside it, so an 8 GB phone could run out of memory, and Android closed Thunai. Now (`lean` in `llm.cpp`):

- each piece goes from the storage straight into its final place, a piece at a time;
- the two lists that a word needs only one row of, 1.5 of the 2.6 GB, stay in the file and are read when needed. llama.cpp can do that for the bigger one; `llama-patch.cmake` adds the smaller one.

The same file on an ARM server, two threads, with only the instructions that a Snapdragon 710 has:

| | before | now |
|---|---|---|
| most memory while loading (own + file) | 3,860 MB (1,350 + 2,500) | 1,380 MB (1,370 + 10) |
| while answering | 3,970 MB | 1,500 MB |
| loading | 6.6 s | 3.1 s |
| reads / writes a second | 194 / 16.8 tokens | 191 / 16.1 tokens |
| 12 answers | | the same, word for word |
| with at most 1.5 GB for it: loading, writes a second | 8.3 s, 6.3 tokens | 3.5 s, 13.7 tokens |

The own memory couldn't be taken back by Android, the part from the file could, but only by reading it again and again, which is what the last line shows. A server isn't a phone: on a Realme X this wasn't measured. Leaving the weights in the file altogether would take even less, but Gemma then read a question 4 times and wrote 1.5 times slower, so that isn't done.

If the app still ends while it loads, Thunai asks Android why (Android 11 and later, `LoadEnd.kt`). Only two ends in a row for want of memory, or by a crash, stop it from trying again, and the message says which it was. Closing the app yourself doesn't count.

## The command list

`app/src/main/assets/commands.tsv` holds 264 commands for Linux, U-Boot and GDB (programs, core dumps, threads, a board with gdbserver, the kernel with KGDB, JTAG with OpenOCD). `commands/CommandList.kt` looks there first when a question is about one of these, which takes less than a millisecond. The model gets the one to three commands that fit and explains them, and the answer names them under it. To join a running program it gives `gdb -p`, and gdbserver only when the question speaks of a board or another machine: with both, Gemma took the wrong one. When nothing fits, the model answers alone, as before.

**To add a command**, add one line with five fields and a tab between them:

```
group	command	what it does	other words people ask with	source
linux	i2cdetect -l	Lists the I2C buses of the board, with the number and name of each.	i2c buses adapters show available	i2cdetect(8)
```

The group is `linux`, `uboot` or `gdb`. Commands of the same worth are taken in the order of the file. Then add a question for it to `app/src/test/resources/commands.tsv`, with the command that must come first; the test says if a question finds something else.

Every entry was checked against the manual page, the kernel or U-Boot documentation, the source, or the tool's own help. The model can still explain a command wrongly, and a command can differ in an older version of a tool.

## Self-test

Settings › Advanced › Run the self-test asks 129 fixed questions through the same code as the chat and writes a report: question, expected answer, answer, online source, seconds to the first word, words per second, the text for the voice, and errors. The voice makes the sound of each sentence without playing it. No app is opened, nothing is set or added, and chats and notes are left out. The report is a text file on the phone, which goes out only when you share it. The questions are in `SelfTest.kt`.

Three questions test hearing: the phone's voice says a sentence into a file, and the app listens to that. They need the Tamil download and the phone's Tamil voice, so they only run on a real phone, and the report says when they were left out. The microphone and a noisy room aren't tested by them. The report also says how much memory was free for the Tamil part.

## Limits

A model this small is good for everyday questions, short writing and explanations, but it makes mistakes on difficult subjects and can invent details. Check what matters, above all about health, money and law. It is most reliable when it answers from your own notes. It can't read scanned PDFs or pictures.
