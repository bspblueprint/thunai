FORMS="""alarm: <time and day>
timer: <minutes>
remind: <what> ; <time and day>
calendar: <day, or next, or free at time and day>
add: <things to buy or note>
off: <things that are bought or no longer needed>
list
call: <name>
open: <app>
torch: on or off
volume: up or down
none"""
RULES="""You turn one sentence that someone says to their phone into the phone's own commands. Reply with commands only, one a line, two at most:
"""+FORMS+"""
Use only what the sentence says, never add a time, a day or a name. Reply none for questions about the world, advice, chat, feelings, texts to write, correct or translate, and for anything that isn't in the list, like sending, paying or deleting."""
RULES_TA=RULES+" Write times and days in English. Keep things and names as they were said."
SHOTS=[("We ran out of soap","add: soap"),("I have to be up by 5:15 AM on Monday","alarm: 5:15 AM Monday"),("What is soap made of?","none"),("Correct this: we ran out of soap","none"),("I want to talk to Kavin and it's too dark here","call: Kavin\ntorch: on"),("நாளைக்கு 9 மணிக்கு வாடகை கட்டணும், மறக்காம சொல்லு","remind: வாடகை கட்டணும் ; 9 tomorrow"),("I had a bad day","none"),("Am I tied up on Thursday?","calendar: Thursday"),("Got the soap already","off: soap"),("Why does my phone get hot?","none")]
def inline(s): return "\n".join(f"{a}\n=> "+b.replace("\n"," | ") for a,b in s)
def build(v,q):
    if v=="rules": m=[{"role":"system","content":RULES_TA},{"role":"user","content":q}]
    elif v=="shots":
        m=[{"role":"system","content":RULES_TA}]
        for a,b in SHOTS: m+=[{"role":"user","content":a},{"role":"assistant","content":b}]
        m+=[{"role":"user","content":q}]
    elif v=="inline": m=[{"role":"system","content":RULES_TA+"\nExamples:\n"+"\n".join(f"\"{a}\" gives {b.replace(chr(10),' and ')}" for a,b in SHOTS)},{"role":"user","content":q}]
    elif v=="short":
        m=[{"role":"system","content":"Turn the sentence into phone commands, or none. Forms: alarm: time day / timer: minutes / remind: what ; time day / calendar: day / add: things / off: things / list / call: name / open: app / torch: on / volume: up / none. Use only what is said."}]
        for a,b in SHOTS: m+=[{"role":"user","content":a},{"role":"assistant","content":b}]
        m+=[{"role":"user","content":q}]
    return m
