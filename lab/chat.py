"""What Gemma says after the app's own answers: prints every answer. The turns are those that the app sends."""
from ask import *
SYS="You are Thunai, a helpful assistant. Answer briefly, in simple and correct English. If you are not sure, say so. Never invent facts or numbers."
SP="\n\n(We are talking aloud: answer in two to four short sentences. No lists, tables or code unless I ask.)"
CAL="(I read out a day of your phone's calendar here. What was in it isn't shown to me. For anything about it, ask me: What's on my calendar today?)"
LIS="(I kept or read one of your lists here. What is on it isn't shown to me. For it, ask me: What's on my shopping list?)"
CAL2="(Here the app read out the phone's calendar.)"; LIS2="(Here the app answered from the lists on the phone.)"
SK="\n\n(The app you are part of can do this on the phone when asked in these words: keep lists (\"Add milk to my shopping list\"). Never say that it can't. Nothing was done for this message, so don't say that it was.)"
TIME="\n\n(From my phone, right now: it is 9:13 AM on Sunday, 27 December 2026, India Standard Time.)"
def go(name,h,qs):
    for q in qs:
        a=ask([('system',SYS)]+h+[('user',q)],t=0,mx=80).replace('\n',' / '); print(name,'|',q.split('\n')[0],'|',a[:260],flush=True)
S=['Dot on.','Touch on.','Tosh on.','Dog on','Dutch on','What on','Porch on.','Tot on.']
for n,c in(('cal-now',CAL),('cal-short',CAL2)):
    go(n,[('user',"What's on this week?"),('assistant',c)],[s+SP for s in S]+[s for s in S[:3]])
go('none',[],[s+SP for s in S])
L=['We ran out of milk.','Milk is already on my list.','Is it there?','Already milk is there in my list.','Did you add milk?','Why did you ask me?','What did you add?','Is milk there?','Then why are you asking?','Yes','Okay','Check it once again.','Can you see it?']
for n,c in(('list-now',LIS),('list-short',LIS2)):
    go(n,[('user','Add milk to my shopping list.'),('assistant',c)],[l+SP for l in L]+['Milk is already on my shopping list.'+SK+SP,'Already milk is there in my shopping list'+SK])
go('list-none',[],['We ran out of milk.','We ran out of milk.'+SP,"I need to know what is in my shopping list."+SK,'You have my shopping list?'+SK+SP,'Is milk in my list?'+SP])
NK="\n\n(The app you are part of can do this on the phone when asked in these words: keep what the user wants to remember (\"Remember that my exam is on Feb 2\"). Never say that it can't. Nothing was done for this message, so don't say that it was.)"
go('note',[],["Remember that my exam is on Feb 2, then in a new chat, when is my exam?"+TIME+SP,"Remember that my exam is on Feb 2, then in a new chat, when is my exam?"+TIME+NK+SP,'When is my'+TIME+SP,'What is the'+SP,'Can you keep this in your memory my exam is in Feb 2'+TIME+NK,'Remember that I use Yocto, now write a recipe for hello world'+NK])
