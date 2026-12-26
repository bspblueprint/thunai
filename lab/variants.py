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
S3=[("We ran out of soap","add: soap"),("I have to be up by 5:15 AM on Monday","alarm: 5:15 AM Monday"),("What is soap made of?","none"),("Tell me when 8 minutes are over","timer: 8 minutes"),("Am I tied up on Thursday?","calendar: Thursday"),("Correct this: we ran out of soap","none"),
("I want to talk to Kavin and it's too dark here","call: Kavin\ntorch: on"),("நாளைக்கு 9 மணிக்கு வாடகை கட்டணும், மறக்காம சொல்லு","remind: வாடகை கட்டணும் ; 9 tomorrow"),("I had a bad day","none"),("Is there anything for me this week?","calendar: week"),("Got the soap already","off: soap"),
("I need to learn to swim","none"),("சோப்பு முடிஞ்சு போச்சு","add: சோப்பு"),("கவின்கிட்ட பேசணும்","call: கவின்"),("At 6 PM I have to water the plants","remind: water the plants ; 6 PM"),("What should I buy for a picnic?","none"),("What is still on my list?","list"),("I bought a new bike","none"),
("When is my next one?","calendar: next"),("Do I have time at 2 PM tomorrow?","calendar: 2 PM tomorrow"),("I'd like to hear songs on Spotify","open: Spotify"),("கொஞ்சம் சத்தமா பேசு","volume: up"),("Your voice is too much for me","volume: down"),("எனக்கு தூக்கம் வருது","none"),("The sugar is almost over","add: sugar"),("I have to take my vitamins at 7 PM today","remind: take my vitamins ; 7 PM today"),("What do I have to buy?","list"),("Can I squeeze in a visit at 1 PM?","calendar: 1 PM"),("Correct this: remind me water plants","none")]
R3="You pick the phone's own commands for what someone says, or none: "+"alarm, timer, remind, calendar, add (to the shopping list), off (the list), list, call, open, torch, volume, none. None is for questions about the world, talk, and texts to correct, translate or write. Use only what was said."
NAT="""Say what the person wants as a short order to their phone, in one of these forms. For two wishes, use two lines.
Wake me at TIME DAY.
Set a timer for LENGTH.
Remind me to DO THIS at TIME DAY.
Tell me my plans for DAY.
Am I free at TIME DAY?
What is next in my calendar?
Add THINGS to my shopping list.
Take THINGS off my shopping list.
What is on my shopping list?
Call NAME.
Open APP.
Torch on.
Torch off.
Louder.
Quieter.
Say "No order." for a question about the world, talk, feelings, and texts to correct, translate or write. Use only what was said."""
def nat(a):
    out=[]
    for l in a.split("\n"):
        k,_,d=l.partition(": ")
        out.append({"add":f"Add {d} to my shopping list.","alarm":f"Wake me at {d}.","none":"No order.","timer":f"Set a timer for {d}.","call":f"Call {d}.","off":f"Take {d} off my shopping list.","list":"What is on my shopping list?","open":f"Open {d}.","torch":f"Torch {d}.","volume":{"up":"Louder.","down":"Quieter."}.get(d,"")}.get(k) or (("Remind me to "+d.replace(" ; "," at ")+".") if k=="remind" else {"next":"What is next in my calendar?","2 PM tomorrow":"Am I free at 2 PM tomorrow?"}.get(d,f"Tell me my plans for {'this '+d if d=='week' else d}.")))
    return "\n".join(out)
def back(t):
    """a natural order in the short form, to compare"""
    import re
    F=[(r"wake me (?:up )?(?:at )?(.*)","alarm"),(r"set (?:an? )?alarm (?:for )?(.*)","alarm"),(r"set a timer for (.*)","timer"),(r"remind me (?:to )?(.*)","remind"),(r"tell me my plans(?: for)? ?(.*)","calendar"),(r"am i (?:free|busy) ?(.*)","calendar"),(r"what is next in.*","calendar: next"),(r"add (.*) to my.*","add"),(r"take (.*) off.*","off"),(r"what is on my shopping.*","list"),(r"call (.*)","call"),(r"open (.*)","open"),(r"torch (.*)","torch"),(r"louder","volume: up"),(r"quieter","volume: down"),(r"no order","none")]
    out=[]
    for l in t.split("\n"):
        l=l.strip().rstrip(".?").strip()
        if not l: continue
        for p,k in F:
            m=re.fullmatch(p,l,re.I)
            if m: out.append(k if ":" in k or k in("none","list") else k+": "+(m.group(1) if m.groups() else "")); break
        else: out.append("?? "+l)
    return "\n".join(out)
R4=RULES_TA.replace("none\n","note: <a fact to keep for later, as it was said>\nbrief: <on and a time each morning, or off>\nnone\n",1)
X4=[("The plumber takes 400 a visit, that's good to have for later","note: the plumber takes 400 a visit"),("Every morning at 6:30 I'd like to hear what my day looks like","brief: on ; 6:30 AM"),
("My cousin's shop opens at 10","none"),("I don't want that message each morning any more","brief: off"),("ஸ்கூட்டர் கோவில் பின்னாடி நிக்குது, அப்புறம் கேப்பேன்","note: ஸ்கூட்டர் கோவில் பின்னாடி நிக்குது"),("Good morning, how are you?","none")]
S4=S3[:-4]+X4+S3[-4:]
X5=X4[:5]+[("I swim every morning at 6","none")]
S5=S3[:3]+X5+S3[3:]
S6=S3[:3]+[X4[0],X4[1],X5[5],X4[3]]+S3[3:]
def build(v,q):
    if v=="nat": R,S=NAT,[(a,nat(b)) for a,b in S3]
    elif v=="natshort": R,S="Say what the person wants as a short order to their phone, or \"No order.\" for questions about the world, talk, and texts to correct, translate or write.",[(a,nat(b)) for a,b in S3]
    elif v=="s3": R,S=R3,S3
    elif v=="s3long": R,S=RULES_TA,S3
    elif v=="s4": R,S=R4,S4
    elif v=="s5": R,S=R4,S5
    elif v=="s6": R,S=R4,S6
    m=[{"role":"system","content":R}]
    for a,b in S: m+=[{"role":"user","content":a},{"role":"assistant","content":b}]
    return m+[{"role":"user","content":q}]
