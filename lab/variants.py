import re
SYS="You are Thunai, a helpful assistant. Answer briefly, in simple and correct English. If you are not sure, say so. Never invent facts or numbers."
TA=lambda q:any('\u0b80'<=c<='\u0bff' for c in q)
STEPS=("\n\n(Explain it to an 8th standard student. First line: \"Given:\" and what is asked. Then at most 5 numbered steps. Each step is one short sentence that says what to do and why, then the calculation with = and its result. "
 "Last line: \"Answer:\" and the answer with its unit. Plain text only, no LaTeX.{ta})")
MS=("You teach maths to 8th standard students in India, in short numbered steps. Write each step in one line: what to do and why, then a colon, then the calculation with its result. "
 "Use at most 5 steps. Write plain text like 3/4, x² and √49, never LaTeX. End with a line that starts with \"Answer:\". Answer in the language of the question.")
EX=[("A shop sells 6 pens for ₹90. Ravi buys 10 pens and pays with a ₹200 note. How much does he get back?",
"Given: 6 pens cost ₹90, Ravi buys 10 pens and gives ₹200.\nFind: the money he gets back.\n1. All pens cost the same, so divide to get the price of 1 pen: 90 ÷ 6 = 15\n2. He buys 10 pens, so multiply the price of one by 10: 15 × 10 = 150\n3. The change is what he gave minus the cost: 200 - 150 = 50\nAnswer: ₹50"),
("Solve 3(x - 2) = x + 8",
"Given: 3(x - 2) = x + 8\nFind: x\n1. Multiply out the bracket, so that x stands free: 3x - 6 = x + 8\n2. Take x away from both sides, to have x on one side only: 2x - 6 = 8\n3. Add 6 to both sides, so that only 2x is left: 2x = 14\n4. Divide both sides by 2 to get x: x = 7\nAnswer: x = 7")]
EXT=[("ஒரு வகுப்பில் 40 மாணவர்கள். அவர்களில் 30% பேர் பேருந்தில் வருகிறார்கள். மற்றவர்கள் எத்தனை பேர்?",
"கொடுத்தது: 40 மாணவர்கள், 30% பேர் பேருந்தில் வருகிறார்கள்.\nகண்டுபிடிக்க: மற்ற மாணவர்களின் எண்ணிக்கை.\n1. 30% என்பது 100-ல் 30, எனவே 40-ஐ 30/100 ஆல் பெருக்க வேண்டும்: 40 × 30 / 100 = 12\n2. மற்றவர்களை அறிய மொத்தத்தில் இருந்து கழிக்க வேண்டும்: 40 - 12 = 28\nவிடை: 28 மாணவர்கள்")]
def ex(l): return [m for q,a in l for m in ({"role":"user","content":q},{"role":"assistant","content":a})]
def build(v,q):
    u={"role":"user","content":q}
    if v=="today": return [{"role":"system","content":SYS},u],{}
    if v=="hint": return [{"role":"system","content":SYS},{"role":"user","content":q+STEPS.format(ta=" Write in simple Tamil." if TA(q) else "")}],{}
    if v=="shots": return [{"role":"system","content":MS}]+ex(EXT if TA(q) else EX)+[u],{}
    if v=="shots0": return [{"role":"system","content":MS}]+ex(EXT if TA(q) else EX)+[u],{"temp":0}
    if v=="setup": return [{"role":"system","content":SET}]+ex(SETEX)+[u],{"temp":0,"n":120}
SET=("Turn the maths problem into signs, so that a computer can solve it. Do not solve it. If something is unknown, write \"x = what x stands for\" and an equation with x in the next line. "
 "The last line is \"answer:\" and what is asked, as a calculation. Use only numbers, x, + - * / ^ ( ) sqrt and =.")
SETEX=[("A shop sells 6 pens for \u20b990. Ravi buys 10 pens and pays with a \u20b9200 note. How much does he get back?","answer: 200 - 90 / 6 * 10"),
("Two numbers add up to 50. One of them is 8 more than the other. Find the numbers.","x = the smaller number\nx + (x + 8) = 50\nanswer: x, x + 8"),
("\u0b92\u0bb0\u0bc1 \u0bb5\u0b95\u0bc1\u0baa\u0bcd\u0baa\u0bbf\u0bb2\u0bcd 40 \u0bae\u0bbe\u0ba3\u0bb5\u0bb0\u0bcd\u0b95\u0bb3\u0bcd. \u0b85\u0bb5\u0bb0\u0bcd\u0b95\u0bb3\u0bbf\u0bb2\u0bcd 30% \u0baa\u0bc7\u0bb0\u0bcd \u0baa\u0bc7\u0bb0\u0bc1\u0ba8\u0bcd\u0ba4\u0bbf\u0bb2\u0bcd \u0bb5\u0bb0\u0bc1\u0b95\u0bbf\u0bb1\u0bbe\u0bb0\u0bcd\u0b95\u0bb3\u0bcd. \u0bae\u0bb1\u0bcd\u0bb1\u0bb5\u0bb0\u0bcd\u0b95\u0bb3\u0bcd \u0b8e\u0ba4\u0bcd\u0ba4\u0ba9\u0bc8 \u0baa\u0bc7\u0bb0\u0bcd?","answer: 40 - 40 * 30 / 100"),
("The square of a number is 12 more than the number. Find the positive number.","x = the number\nx^2 = x + 12\nanswer: x")]
