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
R2="""You pick the phone's own commands for what someone says. Reply with one line, or two for two wishes:
alarm: time day (to wake up)
timer: length
remind: what ; time day (a thing to do at a time)
calendar: day, week, next, or time day (what is planned, busy or free)
add: things to buy
off: things already bought
list (what to buy)
call: name
open: app
torch: on or off (dark, light)
volume: up or down (how loud)
none (questions, talk, feelings, texts to correct, translate or write, and anything else)
Never add what wasn't said. Times and days in English, names and things as said."""
S2=[("We ran out of soap","add: soap"),("I have to be up by 5:15 AM on Monday","alarm: 5:15 AM Monday"),("What is soap made of?","none"),("Tell me when 8 minutes are over","timer: 8 minutes"),("Am I tied up on Thursday?","calendar: Thursday"),("Correct this: we ran out of soap","none"),("I want to talk to Kavin and it's too dark here","call: Kavin\ntorch: on"),
("நாளைக்கு 9 மணிக்கு வாடகை கட்டணும், மறக்காம சொல்லு","remind: வாடகை கட்டணும் ; 9 tomorrow"),("I had a bad day","none"),("Is there anything this week?","calendar: week"),("Got the soap already","off: soap"),("I need to learn to swim","none"),("கொஞ்சம் சத்தமா பேசு","volume: up"),("At 6 PM I have to water the plants","remind: water the plants ; 6 PM"),("இன்னைக்கு எனக்கு என்ன இருக்கு","calendar: today"),("I bought a new bike","none")]
def inline(s): return ""
def build(v,q):
    R,S={"shots":(RULES_TA,SHOTS),"r2":(R2,S2),"r2s1":(R2,SHOTS),"bare":("Pick phone commands for what is said, or none.",S2)}[v]
    m=[{"role":"system","content":R}]
    for a,b in S: m+=[{"role":"user","content":a},{"role":"assistant","content":b}]
    return m+[{"role":"user","content":q}]
