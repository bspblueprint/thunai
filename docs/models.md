# Models

[Back to the README](../README.md)

Which AI models answer, how they are kept fast, and how they are tested.

## The two models

Thunai answers with two small models, run by [llama.cpp](https://github.com/ggml-org/llama.cpp) on the phone's processor (on a Pixel 9 Gemma runs in Google's engine, see [below](#pixel-9-phones)). Both are downloaded once from Hugging Face, loaded in the background when the app opens, and stay loaded. No API keys and no cloud AI.

- LFM2.5 350M (Q4_K_M, 229 MB) answers short rewordings.
- Gemma 4 E2B by Google (4-bit, 2.6 GB, thinking off) answers everything else. If it doesn't fit in the phone's memory, Thunai says so and can try again.

Qwen3.5 2B, which answered until version 1.0.96, was taken out for now. Someone who has only that is asked to download Gemma once; the old file stays until its owner deletes it, in the chat or in Settings › Models. To bring it back, put its `ModelChoice` from the Git history (`git log -S"val QWEN" -- "*Models.kt"`) into `llm/Models.kt` with `noThink = true`, and add it to `Models.big`: Settings then offers the choice again.

Each model is downloaded over several connections at once (4 or 8), shown as parts in the bar. The download goes on with the screen off, waits when the network is gone, and continues from where it was after the app was closed. The finished file is checked against Hugging Face's checksum.

Each answer shows which one wrote it. Under an answer of LFM2.5, "Ask Gemma 4" asks the big one again.

## Which model answers

Opening an app, the time, the date and other phone facts are done at once, without a model.

1. Plain rules (`phone/AppNames.kt`, `phone/PhoneFacts.kt`, `phone/ProcessorTalk.kt`, `web/WebQuestion.kt`) do apps, time, date, the processor, weather and prices without a model, and `daily/` the small things of a day.
2. `route/Route.kt` looks whether the request can be a rewording of one short sentence. If not, Gemma answers at once.
3. If it can, LFM2.5 replies with one label, SIMPLE or COMPLEX. Only a clear SIMPLE is answered by LFM2.5.

Step 2 is needed because LFM2.5 350M can't sort requests by itself. Eight different instructions were measured on 95 daily requests. The one in use says SIMPLE to all 40 simple requests, but also to 53 of the 55 hard ones; the others lost simple ones or were no better.

`app/src/test/resources/routes.tsv` holds 184 daily questions with where they belong. The phone test sends them through all three steps. In doubt a request goes to Gemma: it can do the small ones too, only slower.

## Speed

- **On the processor:** on every phone but a Pixel 9 all answers come from the processor. Nothing looks for a graphics chip there.
- **Finds its own best speed:** once for each model, while the app is open and idle, Thunai measures the thread counts that fit the phone, with and without tying them to the fast cores, and keeps the fastest for reading and for writing. Settings › Advanced shows the speed before and after. A question ends a measurement at once.
- **Arm's routines:** on phones, llama.cpp is built with [KleidiAI](https://github.com/ARM-software/kleidiai), which newer processors use.
- **Fast cores only:** until it has measured, Thunai answers on as many threads as the phone has fast cores (2 on a Realme X, 4 on a Pixel 9a). Settings › Advanced can change the number.
- **Quick to start:** the model reads its short instructions once; later starts take that over from a small file. Opening apps, the time and live numbers work while it is still being loaded.
- **Stays loaded:** a quiet notification keeps the models in memory while another app is in front, so that Android doesn't end Thunai. Its button frees the memory, swiping Thunai away closes it, and it can be switched off in Settings › Models.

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

`app/src/main/assets/commands.tsv` holds 259 commands for Linux, U-Boot and GDB (programs, core dumps, threads, a board with gdbserver, the kernel with KGDB, JTAG with OpenOCD). `commands/CommandList.kt` looks there first when a question is about one of these, which takes less than a millisecond. The model gets the one to three commands that fit and explains them, and the answer names them under it. To join a running program it gives `gdb -p`, and gdbserver only when the question speaks of a board or another machine: with both, Gemma took the wrong one. When nothing fits, the model answers alone, as before.

**To add a command**, add one line with five fields and a tab between them:

```
group	command	what it does	other words people ask with	source
linux	i2cdetect -l	Lists the I2C buses of the board, with the number and name of each.	i2c buses adapters show available	i2cdetect(8)
```

The group is `linux`, `uboot` or `gdb`. Commands of the same worth are taken in the order of the file. Then add a question for it to `app/src/test/resources/commands.tsv`, with the command that must come first; the test says if a question finds something else.

Every entry was checked against the manual page, the kernel or U-Boot documentation, the source, or the tool's own help. The model can still explain a command wrongly, and a command can differ in an older version of a tool.

## Self-test

Settings › Advanced › Run the self-test asks 115 fixed questions through the same code as the chat and writes a report: question, expected answer, answer, online source, seconds to the first word, words per second, the text for the voice, and errors. The voice makes the sound of each sentence without playing it. No app is opened, nothing is set or added, and chats and notes are left out. The report is a text file on the phone, which goes out only when you share it. The questions are in `SelfTest.kt`.

Three questions test hearing: the phone's voice says a sentence into a file, and the app listens to that. They need the Tamil download and the phone's Tamil voice, so they only run on a real phone, and the report says when they were left out. The microphone and a noisy room aren't tested by them. The report also says how much memory was free for the Tamil part.

## Limits

A model this small is good for everyday questions, short writing and explanations, but it makes mistakes on difficult subjects and can invent details. Check what matters, above all about health, money and law. It is most reliable when it answers from your own notes. It can't read scanned PDFs or pictures.
