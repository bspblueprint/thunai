# English and maths

[Back to the README](../README.md)

Corrections, practice talks, school problems and sums.

## English

Ask "What was wrong in what I just said?", or talk with Thunai about a topic and get a short correction whenever a sentence needs one, typed or in the live chat. It also turns a sentence into a professional one.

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

So Gemma corrects. LFM2.5, a small model that the app also had until the end of December 2026, isn't in it any more. `Check.kt` then drops most of the wrong changes: of the 70 right sentences in the second set, 1 is still changed with Google's engine and 2 with llama.cpp. "I just talk with my friends" is no longer made "talked" or "talk to": a change of the time counts only if something in the sentence, or the question before it, speaks of the past, and two ways to say the same are both right.

What it can't do: it misses some mistakes (word order, "many works", wrong verbs like "make the homework"). Parakeet writes what it takes for likely, so about 1 spoken mistake in 12 is already put right before Thunai sees it (measured with computer voices, not with people), and pronunciation isn't judged at all.

## Maths, step by step

Ask a school problem, typed or spoken, in English or Tamil: Thunai says what is given, what is asked, and up to about five numbered steps, each with its reason, then the answer. "Why step 2?" explains that step alone. It works for any class; the tests hold problems of the 8th to 10th standard.

Words can allow two readings: "x plus 2 by 4" is x + 2/4 or (x + 2)/4. Then Thunai shows both and asks which one is meant (`maths/Readings.kt`); "1", "the second one" or "with brackets" is enough as an answer.

1. `maths/Tutor.kt` looks first whether the code can solve it: equations with one or two unknowns, quadratic equations, fractions, powers and roots, factorising and expanding, HCF and LCM, interest, profit, discount, percentages, ratios, angles, areas and volumes, speed, work, averages and more; also adding, subtracting and multiplying several expressions (`SolveSigns.kt`, `SolveWords.kt`). It counts with exact fractions (`Exact.kt`), and the steps are there at once. It takes a problem only when every number and every word around it has its place. Anything else goes to Gemma.
2. Gemma writes the steps in a fixed form (`MathLines.kt`). Each line is looked over before it shows: every sum in it is worked out again (`MathCheck.kt`). A wrong result is put right, and Gemma goes on from the right one.
3. Then Gemma puts the problem into signs, as an equation or a calculation, without solving it, and the code works that out. The last line says how that went: the same answer, another one ("Careful"), or that it couldn't be checked.

Measured with this Gemma on a server, not on a phone. On 113 problems written for this test (8th to 10th standard, some in Tamil), Gemma's earlier way of answering got 167 of 226 tries right. Gemma alone in this form got 108 of 113, and the second way gave another answer for all 5 wrong ones; none was called checked. It also differed for 22 right ones, so "Careful" doesn't always mean wrong. On a fast phone Gemma then tries once more, and an explanation that agrees with the second way takes the place of the first. On a fresh list of 44, written after the code was finished, it was 73 of 88 tries before and is 44 of 44 now, of which the code solved 19 by itself. One of the 44 needed the second try; without it, as on a slow phone, that one is wrong and says "Careful". In the live chat, and on phones where Gemma writes slowly, it is asked for at most 3 steps: a fifth less to wait for, and 110 of the 113 right. The code alone solved 56 of the first 70 problems, all right.

`ui/MathView.kt` shows fractions one number above the other, and `voice/SpokenMaths.kt` reads the signs as words. Maths problems are never sent to the internet. A photo of a problem works where Thunai reads photos (Pixel 9); there the sums are checked, but not the answer a second way.

## Sums

Percentages, totals, differences and averages are worked out in code (`maths/Sums.kt`), never by a model. When the numbers are in a text, the model only copies them into a calculation. It counts only if all its numbers are in the text, and the answer shows it: "6%. That is 12 ÷ 200 × 100."
