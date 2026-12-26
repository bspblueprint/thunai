# Thunai

Thunai (Tamil for "companion") is a general AI assistant for Android that runs a small language model on the phone itself, with no account and, apart from optional small lookups, no internet. It helps with everyday questions, writing, learning, planning, ideas and code, and answers from your own notes and documents. You can type or speak.

## What it does

- **Chats offline** with two small models, run by [llama.cpp](https://github.com/ggml-org/llama.cpp) on the phone's processor. Both are downloaded once from Hugging Face, loaded in the background when the app opens, and stay loaded. No API keys and no cloud AI.
  - LFM2.5 350M (Q4_K_M, 229 MB) answers short rewordings.
  - Gemma 4 E2B by Google (4-bit, 2.6 GB, thinking off) answers everything else. If it doesn't fit in the phone's memory, Thunai says so and can try again.

  Qwen3.5 2B, which answered until version 1.0.96, was taken out for now. Someone who has only that is asked to download Gemma once; the old file stays until its owner deletes it, in the chat or in Settings › Models. To bring it back, put its `ModelChoice` from the Git history (`git log -S"val QWEN" -- "*Models.kt"`) into `llm/Models.kt` with `noThink = true`, and add it to `Models.big`: Settings then offers the choice again.

  Each model is downloaded over several connections at once (4 or 8), shown as parts in the bar. The download goes on with the screen off, waits when the network is gone, and continues from where it was after the app was closed. The finished file is checked against Hugging Face's checksum.

  Each answer shows which one wrote it. Under an answer of LFM2.5, "Ask Gemma 4" asks the big one again.
- **English, corrected and practised:** ask "What was wrong in what I just said?", or talk with Thunai about a topic and get a short correction whenever a sentence needs one, typed or in the live chat. It also turns a sentence into a professional one. See "English".
- **Live numbers with their time:** temperature, NIFTY, SENSEX, shares, mutual funds, gold, silver, oil, Bitcoin and money rates come straight from free sources, never from the model. When a source has no answer, or there is no internet, the app says so. See "Gold, shares and other money questions".
- **Companies on the stock market:** "What is ITC current price?", "P/E ratio of Infosys", "Tata Motors fundamentals", then just "and its dividend?" or "What about TCS?". The answer is short, so that it can be said aloud, and a card under it shows the price chart (1 month to 5 years), the fundamentals, a few common checks, growth, sales and profit by year, and who owns the shares.
- **What to buy with an amount:** "I want to invest 25,000 today", then "and for 1,000?", "only IT" or "without Infosys". Thunai analyses companies' numbers, judges today's price ("buy now", "fair price" or "wait"), and splits the money into whole shares. Some days the answer is to buy nothing. See "Investing an amount".
- **The shares you own:** "review my portfolio" or "which of my stocks should I check?". Thunai adds up what they are worth, shows where the money is, and says for each one "fine", "watch" or "review first", with the reason. See "The shares you own".
- **Rules before models:** opening an app, the time, the date and other phone facts are done at once, without a model. See "Which model answers".
- **Arm's routines:** on phones, llama.cpp is built with [KleidiAI](https://github.com/ARM-software/kleidiai), which newer processors use.
- **On the processor:** on every phone but a Pixel 9 all answers come from the processor. Nothing looks for a graphics chip there.
- **Gemma once in memory, not twice:** see "Memory for Gemma".
- **Finds its own best speed:** once for each model, while the app is open and idle, Thunai measures the thread counts that fit the phone, with and without tying them to the fast cores, and keeps the fastest for reading and for writing. Settings › Advanced shows the speed before and after. A question ends a measurement at once.
- **Stays loaded:** a quiet notification keeps the models in memory while another app is in front, so that Android doesn't end Thunai. Its button frees the memory, swiping Thunai away closes it, and it can be switched off in Settings › Models.
- **Quick to start:** the model reads its short instructions once; later starts take that over from a small file. Opening apps, the time and live numbers work while it is still being loaded.
- **Fast cores only:** until it has measured, Thunai answers on as many threads as the phone has fast cores (2 on a Realme X, 4 on a Pixel 9a). Settings › Advanced can change the number.
- **On a Pixel 9, 9a or 9 Pro (Tensor G4) only:**
  - **The graphics chip, or the processor: your choice** in Settings › Models. Gemma 4 E2B runs in [LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM), Google's own engine, and starts on the graphics chip with guessing ahead (speculative decoding). That is fixed and not looked for on each phone. A Pixel 9a measured, in words a second and seconds to the first word: graphics chip with guessing ahead 18.7 and 0.3, graphics chip 13 and 0.3, processor with guessing ahead 11.2 and 1.2, processor 8.8 and 1.2.
  - **Nothing is tested by itself.** Earlier versions tried each way while it was idle, and began again whenever it was interrupted.
  - **When the graphics chip fails** to load, in an answer, or ends the app twice, the processor answers from then on, the same question included. Settings says why and can try the chip again. If it fails only with a photo, only chats with a photo go to the processor. If the processor can't run Google's engine either, Thunai asks for the form of Gemma that llama.cpp runs.
  - **Asks Android for full speed** while an answer is written (its performance hints).
  - **Reads photos** from the camera and the gallery with the same Gemma 4. The part that looks at photos works on the processor and is loaded with the first photo. Photos are kept as small copies in the app and go with their chat.
  - Other phones don't use any of this. The code is `llm/Tensor.kt`, `llm/Way.kt`, `llm/Lite.kt` and `WayTrial.kt`.
- **Answers from your notes:** add text files, logs, code or PDFs (datasheets). The app splits them into parts and keeps a search index on the phone. For each question, the best matching parts are given to the model, and the answer says which file it used.
- **Remembers what you tell it:** "remember that my exam is on Feb 2", and weeks later "when is my exam?", typed or spoken, in English or Tamil. "What did I ask you to remember?" shows the list, and "forget my exam" deletes a note after a yes. See "What you ask it to remember".
- **Knows what the phone knows:** a question that can need it carries the phone's date and time, so the model doesn't make them up. Questions about the battery, storage, memory, internet connection, phone model, language or next alarm carry those too. All of it stays on the phone.
- **Opens apps:** say or type "open YouTube". This doesn't use the model. If the name could mean several apps, or was only half understood, Thunai asks. The list of your apps stays on the phone.
- **Sets alarms and timers:** "set an alarm for 6 AM", "wake me up every weekday at 6:30 AM to go for a walk", "set a timer for 10 minutes", or the same in Tamil ("காலை 6 மணிக்கு அலாரம் வை"), typed or spoken. They go into the phone's own Clock app, which rings them. If the time isn't clear ("6"), Thunai asks: morning or evening? It says exactly what was set, and "set" only when Android shows the alarm. Android's Clock app takes a single alarm only for the next 24 hours, so for a later day Thunai offers a reminder in the calendar. Changing and stopping them is done in the Clock app. No model is needed.
- **Adds tasks and reminders:** "remind me to call the bank tomorrow at 5 PM", "add a task to buy milk on Monday", or "நாளை காலை 9 மணிக்கு பால் வாங்க நினைவூட்டு". They go into the phone's Google calendar, and the calendar app reminds you at the time. Android asks for the calendar the first time. If no Google calendar is on the phone, Thunai adds nothing, says so and offers to open Google Calendar: being signed in to Google isn't enough. In the Google Calendar app, "Share Google Calendar data with other apps" (Settings, General) must be on, and Calendar sync for the account. A task in a Google calendar goes to your Google account when the phone syncs, like anything else in it.
- **Tells your day:** "what's my day?", "what's on my calendar tomorrow?", "do I have a meeting on Friday?", or "இன்னைக்கு என்ன மீட்டிங் இருக்கு", typed or spoken, offline. And each morning as a notification, if you switch it on. See "The day and the morning brief".
- **Everyday things, without a model:** "what's next?", "what's on this week?", "am I free at 5?", "add milk to my shopping list", "EMI for 5 lakh at 9% for 5 years", "torch on", "call Amma", in English and Tamil. See "Everyday things".
- **Knows its own processor:** "what is the processor in this mobile?", "how many cores?", "which are the efficient cores?", "what is the CPU speed now?" or "test the CPU speed", typed or spoken, in English or Tamil. See "The phone's processor".
- **Looks up small things** when the phone is online, so that a small model can answer them too: "who is…", news, the weather in a town, and money rates. See "What is sent". It can be switched off in Settings, and without internet nothing changes.
- **Voice, offline:** answers are read aloud while the model is still writing, starting with the first few words, by the phone's own voice, in English and Tamil. See "The voice". To speak your questions, tap the microphone; the words show while you speak, and it stops when you pause. Parakeet 110M (108 MB), run by [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx), turns speech into text, in English.
- **Live voice chat:** tap the robot next to the microphone and just talk. It listens, answers aloud while it writes, then listens again, hands-free, until you end it. The screen stays on for that time. A small robot shows whether it listens, thinks or speaks. Tap it to cut in.
- **Tamil in the live chat:** speak Tamil, English or both, and Thunai answers in the same language. It hears which one you speak; the button next to End goes round Auto, தமிழ் and English. The Tamil part is a download of its own (502 MB), offered there and in Settings › Speech to text. The time, the date and opening an app work in Tamil without the model. Live prices, weather and news can so far only be asked for in English (what to buy with an amount works in Tamil too), and Thunai says so instead of making a number up.
- **Past chats** are kept on the phone, in the side panel.
- **Updates itself** from this project's GitHub releases. Android asks before it installs. A downloaded version stays on the phone until it is installed: if Android's question is missed or cancelled, Settings › About installs it without a second download, also after a restart (`update/KeptUpdate.kt`). Its size, checksum and signature are checked before each try, and a newer version is offered in its place.
- **Opens with the power button:** choose Thunai as the phone's default assistant, and holding the power button, or swiping up from a lower corner, opens the live chat, already listening. See "The assistant button".

Chats, notes, voice, your lists, your contacts and what is in your calendar never leave the phone. A task that you ask for goes into your calendar, which your phone may sync with Google.

## What is sent

If you pick a Tamil voice marked "Needs internet" (see "The voice"), the Tamil it reads aloud goes to its maker. Nothing else about voices is sent.

With "Look up small things online" on, and only for a question that `web/WebQuestion.kt` finds fit for it, these words are sent, over HTTPS and without an account or key:

| Question | Goes to | What is sent |
|---|---|---|
| Facts ("who invented the transistor") | Wikipedia | the question's search words |
| News, or facts that change | Google News (and Wikipedia) | the question's search words |
| Weather | Open-Meteo | the town's name, then its position. Never the phone's own location. |
| Gold and silver | Bhavflow (Yahoo Finance if it doesn't answer) | the city's name. Without one, Chennai is asked for. |
| Prices of shares, indices, oil and Bitcoin | Yahoo Finance | the index or the company's name or symbol. This is the feed behind its website, without an official promise that it stays, and for personal use. |
| A company's numbers (P/E ratio, fundamentals) | Screener.in | the company's symbol. Its page is read as in a browser, for personal use. |
| A mutual fund's NAV | MFapi.in | the fund's name |
| Rates and events of the day (repo rate, IPOs, top gainers) | Google News | the search words. The headlines are shown as they are, without a model. |
| Which shares to buy | Screener.in or, if you connected it, your Tickertape account; Yahoo Finance; Google News | the names of the companies that are looked at. Never the amount, or how long it can stay. |
| The shares you own | the same services | the names of the companies. Never how many you have or what you paid. |
| Money rates | Frankfurter | the two currencies, not the amount |

The services also see the phone's internet address, as every website does. Never sent: earlier messages, notes, voice, anything longer than 160 characters or with line breaks, code, links, e-mail addresses or long numbers, and questions with "my", "this" or board work in them, unless they start with "search for". Questions about a text you pasted or about an earlier message are not looked up either. Each answer shows what was sent, and names a source only if the answer came from it.

Models and updates come from Hugging Face and GitHub.

## Gold, shares and other money questions

No number in these answers comes from a model, and each has its time.

- **Gold and silver** (`web/GoldRate.kt`): the rate that the city's association of jewellers has on its board today, as [Bhavflow](https://bhavflow.com) shows it, for the carat, weight and city that were asked for. Chennai's jewellers publish 22 and 18 carat; 24 carat is worked out from 22, and the answer says so. A city without a rate of its own gets Bhavflow's rate for all of India (open data, CC BY 4.0). Only when neither answers is the world price given, and called that: it is lower, because it is without Indian duty.
- **Companies** (`web/Stocks.kt` for the questions, `web/StockData.kt` for the answers): price and chart from Yahoo Finance, everything else from the company's public page at Screener.in. "Usual P/E" is an estimate: each week's price of five years by the profit per share of the last full year at that time, and of these the middle one. The checks are common rules of thumb (return on equity and capital from 15%, growth from 10% a year, debt up to half of the owners' money, interest covered 3 times), not advice.
- **Names:** `web/Companies.kt` lists more than 200 companies by the names people say, so that "ITC current price" is understood without the word "share". Others are found when "share" or "stock" is said. Add a line there for more. "Tata Motors" gives both companies that it became in 2025. The microphone writes "I2C" for "ITC"; with a word like "share price" next to it, ITC is meant.
- **Not used:** the NSE's own website, because its terms forbid reading it automatically, and Google Finance, which shows an app only a page that checks for a browser.

The self-test asks nine more questions about these.

## Investing an amount

"I want to invest 25k", "I have 1,000 rupees today, which stocks should I pick?" or "25 ஆயிரம் ரூபாய் முதலீடு செய்ய வேண்டும்". `web/Invest.kt` understands the question, `web/Planner.kt` works out the answer. No model has a say in it, and no company is written down as a pick: the numbers of the day decide. Thunai places no orders.

1. **The business.** The checks of a company's card, over years and for the last quarter. Out goes a company with a loss, a return on equity under 12%, debts of 1.5 times the owners' money or more (not for banks), 10% or more of the promoters' shares pledged, a last quarter with 15% less profit than a year before, fewer than 6 in 10 good checks, or too few numbers. So does one with news of the last 60 days about fraud, a regulator's probe or a new owner (`News`). News about leaders or a poorer outlook is shown. A CEO's character can't be measured.
2. **Today's price.** The P/E ratio against what was usual for this company in five years. Up to that: buy now. Up to 15% over it: fair. More: wait, with the price at which to look again. Without five years of prices, the P/E of its industry is used. A price more than 25% over its 60-day average, or a P/E over 60, also means wait. A metal or mining company is never more than fair: its P/E is lowest when metal prices are high. This says whether a price is fair, not when it will rise.
3. **The money.** One company of each industry, in whole shares, 2 to 6 companies by the amount, and no more than 40% in one from ₹10,000 on. A fair price gets less than a good one. If too few companies are good and fairly priced, the rest of the money waits.

Money that is needed within three years gets no shares, but the advice to use a bank deposit.

**Three ways of thinking** are shown for each company, also where they disagree: low price first (after Anand Srinivasan), quality first (after [Warren Buffett](https://www.berkshirehathaway.com/2001ar/acq.html): steady earnings, good return on equity, little debt) and growth at a fair price (after Raamdeo Agrawal's [QGLP](https://www.motilaloswalmf.com/motilal-oswal-edge/qglp)). The limits (`Planner.views`) are this app's own; none of it is these people's advice. For Anand Srinivasan no published rules were found: the limits are ones that people who follow him use (P/E below 22, up to 25 for steady companies; banks up to 1.5 times book value).

**Where the numbers come from.** Without an account: the public pages of about 25 well-known companies at Screener.in, listed by industry in `Sector`. That list is where the search begins, not a list of good shares; change it there.

**With your Tickertape account** (Settings › Shares) the 500 biggest companies are searched, over the [server that Tickertape runs for AI apps](https://www.tickertape.in/mcp). You sign in on Tickertape's own page in your browser (OAuth 2.1 with PKCE), so Thunai never sees a password. It asks for the scope `market_data`, and for `portfolio` only if you choose "with my stocks"; never for `trade`. `Tickertape.READS` and `Tickertape.MINE` in the code are the whole list of tools it can call: four that read. The key is kept on the phone, locked by Android's key store, and is never logged. If Tickertape doesn't answer, Screener.in is used and the answer says so. The unit tests sign in at a small server of their own; no test signs in at the real one.

## The shares you own

"Review my portfolio", "How are my stocks doing?" or "என் போர்ட்ஃபோலியோ எப்படி இருக்கு". `web/Holdings.kt` does all sums and gives the verdicts; no model has a say, and Thunai places no orders.

**What you own** comes from your Tickertape account, if you connected it "with my stocks". Otherwise write it: "My stocks: ITC 10 at 400, Infosys 5 at 1,500" in the chat, or one on each line in Settings › Shares, where a broker's list can be pasted too. The list stays on the phone, locked by Android's key store. Lines that weren't understood are shown.

**What the review has:** what was paid, today's value and the gain; the parts by industry and by size of the company; for each holding its last quarter against the same quarter a year before, its price against what was usual, its debts, and news of the last 60 days about its leaders, fraud, a change of owner or falling profit.

**The verdicts** (`Review.judge`) use the numbers of the day and this app's own limits:

- **Review first:** a loss in a year or in the last quarter, debts of 1.5 times the owners' money or more (not for banks), 25% less profit in the last quarter or worse, 10% or more of the promoters' shares pledged, a warning list, or serious news. It means "read why", not "sell".
- **Watch:** 10 to 25% less profit in the last quarter, falling profit over years, a return on equity under 10%, debts of 1 to 1.5 times, a price of more than 1.3 times the usual P/E, news about leaders or the outlook, or 20% or more of all the money in this one company.
- **Fine:** none of these. **Can't tell:** too few numbers. A fund, as for gold, isn't judged.

Being on no warning list is never told as "no problems": such lists show no losses, debts or bad news.

**Plans know what you own.** An amount to invest doesn't go into a company that already has 10% of your money, or into an industry with 30% (`Planner.spare`), and the answer names what was left out for that. If you ask for one industry yourself, it is used.

## English

**What was wrong?** "What was wrong in what I just said?", "Any grammar mistake in my last message?", "Correct my previous sentence", in English or Tamil, typed or in the live chat. Thunai takes the last message exactly as it was typed or heard, and gives the right sentence, what changed, and why. If nothing was wrong it says so. A sentence can also come with the question: "Correct my English: ...".

**Practice talk.** "Let's practise English", or "English practice" in the side menu. Take a topic (team meeting, interview, daily life) or say another. Each answer begins with one line, "Say: ...", only if the sentence had a mistake. After it come the answer and a question. "Stop practice" ends with the kinds of mistakes that came most often and the sentences to say again. In a practice talk nothing else is started: "I set an alarm for 6" sets no alarm. The talk is kept like every chat, on the phone only.

Outside a practice talk nothing is corrected unless asked, and other answers go the same way as before.

How it works (`english/`):

- **Gemma writes only the right sentence.** `Check.kt` compares it with what was said. Capitals, punctuation, "um" and short forms don't count, and neither does a change of style or of everyday Indian English ("cousin brother", "revert", "only" at the end). What is left is a mistake.
- **The reasons are rules, not the model's words** (`Reasons.kt`), so they can't be made up. Where no rule fits, only the change is shown.
- **The summary is counted**, not written by a model.
- **In the live chat** a word is often misheard. When the change sounds like what was heard ("five ears old"), Thunai asks "Did you mean ...?" instead of correcting it.
- **An answer in a practice talk is two short tasks** for the model, the check and the answer. In one task it forgot the correction or corrected right sentences much more often. On the processor the chat is put aside in between, so that it isn't read again.

Measured on a server with the same model files, with sentences written for this test: mistakes that Tamil speakers often make, and right ones, casual and Indian English among them. The instruction was chosen with the first set; the second was kept for the end.

| | right sentence given | right sentences changed by the model |
|---|---|---|
| LFM2.5, as it corrected before | 12 of 60 | 48 of 50 |
| LFM2.5, the best of its instructions | 24 of 60 | 21 of 50 |
| Gemma, llama.cpp | 58 of 60 | 2 of 50 |
| Gemma, Google's engine | 57 of 60 | 2 of 50 |
| **Second set:** Gemma, llama.cpp | 79 of 83 | 2 of 70 |
| **Second set:** Gemma, Google's engine | 75 of 83 | 4 of 70 |

So corrections go to Gemma, not to LFM2.5. `Check.kt` then drops most of the wrong changes: of the 70 right sentences in the second set, 1 is still changed with either engine.

What it can't do: it misses some mistakes (word order, "many works", wrong verbs like "make the homework"). Parakeet writes what it takes for likely, so about 1 spoken mistake in 12 is already put right before Thunai sees it (measured with computer voices, not with people), and pronunciation isn't judged at all.

## The voice

Answers are read by the phone's own text-to-speech, in English and Tamil, with voices that work offline (`voice/PhoneVoice.kt`). Each sentence is read in its language. A sentence with any Tamil in it goes to the Tamil voice, which also reads English words. Settings › Voice lists each Tamil speaker of the phone once, with a Play button; the one picked there reads Tamil in Thunai, whatever the phone's own setting says. Without a pick, a woman's voice speaks. Android doesn't tell who is speaking, so that comes from the names of Google's voices and, for any other voice, from how high it sounds (`voice/TamilVoices.kt`). Google's engine has the same speaker as a voice for the phone and as one that needs the internet: Thunai uses the one on the phone, and shows the other, marked "Needs internet", only for a speaker the phone doesn't have. That one sends the Tamil it reads to its maker, so it speaks only when it was picked; without internet, the voice on the phone reads. If the Tamil voice isn't on the phone, Thunai says so and opens Android's screen for downloading it. The voices of earlier versions (Piper and Kokoro) are deleted from the phone at the first start.

`voice/SpokenText.kt` prepares the text: units become words ("50 ms", "100 MHz"), code is not read out, and no other word is left out. Names from U-Boot are said without their signs (`${kernel_addr_r}` is "kernel address r"), and the dash of an option is said ("i2cdetect dash l"). Under an answer that was read aloud stands how long it took until the first word was heard.

## The assistant button

Settings › Assistant button opens Android's own page for the default assistant. An app can't ask for this role with a question of its own. Choosing Thunai there means that the assistant before it, such as Gemini, no longer opens with the button; choose it again on the same page to go back.

- **Nothing waits in the background.** Android takes a plain screen as an assistant ([its rules](https://source.android.com/docs/core/permissions/android-roles)), and `AssistActivity.kt` is one. The other way, a voice interaction service, would be kept running all day and would have to be the phone's speech to text for every other app. There is no wake word.
- **The first words aren't lost.** `voice/EarlySound.kt` records from the moment the screen is there, while speech to text and the models are still being loaded.
- **If it can't begin**, because the microphone isn't allowed or something isn't downloaded, a page says what is missing, with a button for it.
- **Over the lock screen** a screen of its own shows a new live chat, without the earlier chats and the notes. It answers general questions and sums, the time, the date and the battery. Whatever is about the owner, opens an app, sets an alarm or needs live prices waits: Thunai asks for the code, and then does it (`Locked` in `Assistant.kt`). It ends when the screen goes off, or after 40 seconds without a word.
- **What was on the screen** can be handed to an assistant by Android. Thunai doesn't read it.

`tools/test-assistant.sh` tries it from outside on a test phone, with its power button.

## The live chat in other apps

Leave Thunai, or tap the button on the right in the live chat, and the chat goes on. A small robot floats over the other app: tap it to come back, tap the red button to end the chat, or push it aside. Android hides it over its own settings, and asks once whether Thunai may show over other apps; without that, the chat goes on with its notification alone, which has an End button too. The microphone is on only from the live chat's beginning to its end. While another app plays a video, music or a game through the loudspeaker, or during a phone call, Thunai pauses instead of answering that. After 10 minutes without a word behind another app, the chat ends. See `TalkService.kt` and `ui/Bubble.kt`.

## The phone's processor

A model makes these facts up: asked on a Realme X, it named a chip of another maker. So `phone/Processor.kt` reads them from the phone, and `phone/ProcessorTalk.kt` puts them into words. Nothing is sent, and Android asks for no permission.

| | Read from |
|---|---|
| Name of the chip | Android's `Build.SOC_MODEL` (Android 12 and later). Before that, the chip's number in `Build.BOARD` or `/proc/cpuinfo`, such as "sdm710", and a small table of the names Qualcomm sells them under |
| Cores and their kinds | `/proc/cpuinfo` and each core's `cpuinfo_max_freq` |
| Speed now | each core's `scaling_cur_freq`, the middle one of five looks within a third of a second |

What the phone doesn't tell, Thunai says it doesn't know: a chip's number that isn't in the table is given as the number. A question is answered this way only if every word of it is known to `ProcessorTalk`, so one about another phone, a board or processors in general goes to the model, without this phone's facts. Speech to text often writes "calls" or "cause" for "cores"; after a question about the processor that is understood.

**The test** takes about four seconds: simple sums on one core of each kind, then on all cores, then the clock that all cores really reach together. A clock well under the top speed means that Android holds the cores back, for heat or to save battery. No model works meanwhile. It is this app's own test: its numbers can't be compared with those of benchmark apps, or with the speed test of the models.

The self-test asks six more questions about these.

## Sums

Percentages, totals, differences and averages are worked out in code (`maths/Sums.kt`), never by a model. When the numbers are in a text, the model only copies them into a calculation. It counts only if all its numbers are in the text, and the answer shows it: "6%. That is 12 ÷ 200 × 100."

## Everyday things

Each of these is understood by plain rules in `daily/`, done in code, and answered at once. No model has a part in it, so no number, name or event can be made up, and it works while the model is still being loaded.

- **Your calendar** (`DayTalk.kt`): what is next, a week, the weekend, and whether you are free at a time, in a part of the day, or from one time to another. It only reads. "At 5" without morning or evening means 5 PM, and the answer always says the time and the day it looked at. All-day events are named, but don't make you busy.
- **Lists** (`ListTalk.kt`, `Lists.kt`): "add milk and eggs to my shopping list", "what's on my list?", "take milk off". Any name makes a list. The page Lists in the side menu shows them, to tick things off in a shop. A whole list is emptied only after a yes.
- **Sums** (`DailySums.kt`): the monthly payment of a loan, a bill split among friends, a discount or GST, units (also sovereigns, cents and grounds), and the days between two dates.
- **The phone** (`PhoneTalk.kt`, `PhoneControl.kt`): the torch and the volume. Android lets only you switch Wi-Fi, Bluetooth, mobile data, the brightness and silent mode: Thunai says so and opens the page for it.
- **Calls** (`CallTalk.kt`, `Contacts.kt`): "call Amma" finds the contact and opens the phone's dialer with the number. You press the call button: Thunai never calls or sends anything by itself. If several people or numbers fit, or the name only sounds alike, it asks. Android asks for the contacts the first time you say a name, after Thunai has said why.
- **What it can do** (`Skills.kt`): "can you access my alarms?" gets a true answer and an example. A question to the model about such things carries one line about it, and no other question does.

What is in the calendar, the lists and the contacts isn't shown to the model, sent, logged or spoken by a voice that needs the internet. What was asked about them doesn't go into a later web search either.

**In your own words** (`agent/Agent.kt`): "we ran out of milk", "it's too dark here", "I must be up by 6 AM tomorrow", "the car is on level 2, help me find it later", "tell me my plans every morning at 7". When no rule knows a sentence, but it sounds like something the app can do, Gemma picks one of the app's own actions and writes it as one short line, such as `add: milk`. It does nothing itself. The code checks the line: each name, thing and number must be in your sentence, and the time is read from your own words. What only looks (the calendar, a list) is shown at once. Before anything is changed, Thunai asks: "Should I add milk to your shopping list?" A note is kept in your own words, never in the model's. If a time is missing, it asks for that. Two requests in one sentence are split by a rule (`agent/Jobs.kt`), or by Gemma.

Measured with Gemma 4 E2B on a server, at temperature 0: of 140 such sentences, 126 led to the right question or answer, and the others to an ordinary answer, a further question or a wrong offer, which a "no" ends. None of 105 other sentences ("I bought a new car", "Correct this: remind me call bank", "I run every morning at 6") started anything. 60 of the 140 were new to the model's instructions when these were chosen. A rule lets most questions pass without asking Gemma first, so they are as quick as before; for the rest it takes the model a line of about 20 tokens to read. LFM2.5-350M got only 15 of 65 right, so it isn't used. On phones where llama.cpp runs Gemma, the examples (about 1,060 tokens) are read once per version of the app, while nobody waits, and kept in a file; until then, only the rules work. Notes, files, events, contacts and web pages never go into this step.

After midnight, until 4 AM, "tomorrow at 7" can mean the morning that is about to come. When both are still ahead, Thunai asks which one, with the dates.

## Maths, step by step

Ask a school problem, typed or spoken, in English or Tamil: Thunai says what is given, what is asked, and up to about five numbered steps, each with its reason, then the answer. "Why step 2?" explains that step alone. It works for any class; the tests hold problems of the 8th to 10th standard.

1. `maths/Tutor.kt` looks first whether the code can solve it: equations with one or two unknowns, quadratic equations, fractions, powers and roots, factorising and expanding, HCF and LCM, interest, profit, discount, percentages, ratios, angles, areas and volumes, speed, work, averages and more (`SolveSigns.kt`, `SolveWords.kt`). It counts with exact fractions (`Exact.kt`), and the steps are there at once. It takes a problem only when every number and every word around it has its place. Anything else goes to Gemma.
2. Gemma writes the steps in a fixed form (`MathLines.kt`). Each line is looked over before it shows: every sum in it is worked out again (`MathCheck.kt`). A wrong result is put right, and Gemma goes on from the right one.
3. Then Gemma puts the problem into signs, as an equation or a calculation, without solving it, and the code works that out. The last line says how that went: the same answer, another one ("Careful"), or that it couldn't be checked.

Measured with this Gemma on a server, not on a phone. On 113 problems of my own (8th to 10th standard, some in Tamil), as before: 167 of 226 tries right. Gemma alone in the new form: 108 of 113, and the second way gave another answer for all 5 wrong ones; none was called checked. It also differed for 22 right ones, so "Careful" doesn't always mean wrong. On a fast phone Gemma then tries once more, and an explanation that agrees with the second way takes the place of the first. On a fresh list of 44, written after the code was finished: before 73 of 88 tries right, now 44 of 44, of which the code solved 19 by itself. One of the 44 needed the second try; without it, as on a slow phone, that one is wrong and says "Careful". In the live chat, and on phones where Gemma writes slowly, it is asked for at most 3 steps: a fifth less to wait for, and 110 of the 113 right. The code alone solved 56 of the first 70 problems, all right.

`ui/MathView.kt` shows fractions one number above the other, and `voice/SpokenMaths.kt` reads the signs as words. Maths problems are never sent to the internet. A photo of a problem works where Thunai reads photos (Pixel 9); there the sums are checked, but not the answer a second way.

## The day and the morning brief

`phone/CalendarTalk.kt` understands which day is asked for, `phone/DayCalendar.kt` reads that day from the phone's calendars, and `phone/DayBrief.kt` puts it into a few short sentences: whole days, then the events by their time, each with its place. Declined and cancelled events, calendars that are hidden in the calendar app, and the second copy of an event that is in two calendars are left out. Up to six events are named; then it says how many more there are. No model has a part in this, so no event, time or name can be made up.

The names of events can come from anyone who sends an invitation. They are only read out: the model gets a note in their place (`CalendarTalk.UNSEEN`), also for later questions in the same chat. They stay in that chat on the phone. Nothing from the calendar is sent or logged, and a Tamil voice that needs the internet isn't used for it.

**Each morning** (`Morning.kt`, Settings › Morning brief, off at first, 7:30 AM until you change it): Android wakes the app at that time, without the models, and it reads the calendar then and shows a notification. A tap opens Thunai, which reads the calendar once more and the brief aloud. It never speaks by itself. A locked phone that hides private notifications only shows that the brief is ready. It is planned again after a restart (once the phone is unlocked), an update of the app, and a changed clock. If its time was missed, it comes up to four hours later, at the latest when Thunai is opened.

| | How punctual |
|---|---|
| Android 11 and older | at the minute |
| Android 12 and newer | within a minute or two, by a detour (`MorningTime.wake`): to the minute would need a permission meant for alarm clocks, which Thunai doesn't ask for. If Android's battery saving gets in the way, later, or when the phone is picked up. |
| Realme, Oppo and OnePlus | only if the phone's own battery settings let Thunai start by itself and work in the background. Settings › Morning brief says where. |

If Android shows no Google calendar, Thunai says so and never calls the day free: in the Google Calendar app, "Share Google Calendar data with other apps" (Settings, General) must be on.

The self-test asks five questions about this, with made-up events. It doesn't read your calendar.

## Self-test

Settings › Advanced › Run the self-test asks 115 fixed questions through the same code as the chat and writes a report: question, expected answer, answer, online source, seconds to the first word, words per second, the text for the voice, and errors. The voice makes the sound of each sentence without playing it. No app is opened, nothing is set or added, and chats and notes are left out. The report is a text file on the phone, which goes out only when you share it. The questions are in `SelfTest.kt`.

Three questions test hearing: the phone's voice says a sentence into a file, and the app listens to that. They need the Tamil download and the phone's Tamil voice, so they only run on a real phone, and the report says when they were left out. The microphone and a noisy room aren't tested by them. The report also says how much memory was free for the Tamil part.

## The command list

`app/src/main/assets/commands.tsv` holds 259 commands for Linux, U-Boot and GDB (programs, core dumps, threads, a board with gdbserver, the kernel with KGDB, JTAG with OpenOCD). `commands/CommandList.kt` looks there first when a question is about one of these, which takes less than a millisecond. The model gets the one to three commands that fit and explains them, and the answer names them under it. To join a running program it gives `gdb -p`, and gdbserver only when the question speaks of a board or another machine: with both, Gemma took the wrong one. When nothing fits, the model answers alone, as before.

**To add a command**, add one line with five fields and a tab between them:

```
group	command	what it does	other words people ask with	source
linux	i2cdetect -l	Lists the I2C buses of the board, with the number and name of each.	i2c buses adapters show available	i2cdetect(8)
```

The group is `linux`, `uboot` or `gdb`. Commands of the same worth are taken in the order of the file. Then add a question for it to `app/src/test/resources/commands.tsv`, with the command that must come first; the test says if a question finds something else.

Every entry was checked against the manual page, the kernel or U-Boot documentation, the source, or the tool's own help. The model can still explain a command wrongly, and a command can differ in an older version of a tool.

## What you ask it to remember

"Remember that…", "note that…", "make a note:…", "don't forget…" or "… என்று நினைவில் வை" saves one note, and Thunai says back what it saved. It never saves anything by itself. No model takes part: `notes/NoteTalk.kt` understands the sentence, `notes/NoteKeeper.kt` answers, and an answer is always the note's own words, so nothing in it can be made up.

- **Days are worked out when the note is saved** (`notes/NoteDates.kt`), and shown: "tomorrow" is still the right day weeks later. What isn't sure ("every Friday", "the Friday report") stays as words. A birthday comes again every year.
- **Finding a note** (`notes/NoteWords.kt`): the words of the question must stand in the note. An ordinary question gets no note, and "my exam" in a longer question ("how should I prepare for my exam?") gives the model that note alone. If no note fits, Thunai says so and doesn't guess. If one is only close, it is called that.
- **English and Tamil:** a note in one language is found in the other through a list of about 60 everyday words (exam, key, rent, birthday…) and, for names and borrowed words, through their sound ("Kavitha" and "கவிதா"). A less common Tamil word asked about in English isn't found; "show my notes" always lists all of them. Add a line in `NoteWords` for more.
- **A newer note about the same thing** doesn't replace the older one silently: Thunai shows the older one and asks whether to delete it. If both stay, the answer has both, the newest first.
- **"Remind me to…"** goes to the calendar, as before. "Remember to call the bank tomorrow" is saved as a note, and Thunai offers the reminder too, because a note doesn't ring.
- **Not saved:** passwords, PINs, card numbers and codes that open something. Such a sentence is left out of the chat too. It goes by certain words, so an unusual one can slip through.
- **Where they are:** in one file in the app's private folder, without a lock of its own. They are never in a web lookup, the log or the self-test's report. They stay when Thunai is updated, and are gone when it is uninstalled or its storage is cleared. The chat in which you said something keeps those words until you delete that chat.

The menu's page Notes lists them, to change, add or delete. The self-test asks seven more questions about this, with made-up notes that are kept apart from yours and gone afterwards.

## Which model answers

1. Plain rules (`phone/AppNames.kt`, `phone/PhoneFacts.kt`, `phone/ProcessorTalk.kt`, `web/WebQuestion.kt`) do apps, time, date, the processor, weather and prices without a model, and `daily/` the small things of a day.
2. `route/Route.kt` looks whether the request can be a rewording of one short sentence. If not, Gemma answers at once.
3. If it can, LFM2.5 replies with one label, SIMPLE or COMPLEX. Only a clear SIMPLE is answered by LFM2.5.

Step 2 is needed because LFM2.5 350M can't sort requests by itself. Eight different instructions were measured on 95 daily requests. The one in use says SIMPLE to all 40 simple requests, but also to 53 of the 55 hard ones; the others lost simple ones or were no better.

`app/src/test/resources/routes.tsv` holds 184 daily questions with where they belong. The phone test sends them through all three steps. In doubt a request goes to Gemma: it can do the small ones too, only slower.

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

## Limits

A model this small is good for everyday questions, short writing and explanations, but it makes mistakes on difficult subjects and can invent details. Check what matters, above all about health, money and law. It is most reliable when it answers from your own notes. It can't read scanned PDFs or pictures.

## Building

GitHub Actions builds the APK on every push (`.github/workflows/build.yml`). Builds of `main` are published as releases, signed with a permanent key that is locked with the `KEYSTORE_PASSWORD` secret (at least 16 characters). Other builds also run on a test Android 11 phone with real models. Their APK, "Thunai test" with the number of the pull request, installs beside the released app and has its own chats and models. On a Pixel 9 it has a speed test under Settings › About, which starts only when it is asked for. It compares every way to answer, and says on which cores and at which clock the phone really worked.

## Licences

llama.cpp (MIT), Shaderc, glslang and SPIRV-Tools (Apache-2.0, BSD and others), Gemma 4 E2B by Google (Apache-2.0), LFM2.5 350M by Liquid AI (LFM Open License 1.0), sherpa-onnx (Apache-2.0), Parakeet 110M by NVIDIA and Suno (CC-BY-4.0), SraVaani 1.5 by ARTPARK at IISc (MIT), a test recording from FLEURS by Google (CC-BY-4.0), Silero VAD (MIT), Whisper (MIT), PdfBox-Android (Apache-2.0), Apache Commons Compress (Apache-2.0).
