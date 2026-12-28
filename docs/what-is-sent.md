# What is sent

[Back to the README](../README.md)

The AI runs on the phone, and no cloud AI is used. When the phone is online, Thunai looks up small things that the model can't know: "who is…", news, the weather in a town, prices and money rates. You can switch that off in Settings › Internet, "Look things up online". The rest works as before.

Chats, notes, photos, your lists, your contacts and what is in your calendar never leave the phone. A task that you ask for goes into your calendar, which your phone may sync with Google.

**Your voice** stays on a phone that has Google's speech engine on it, such as a Pixel, and on every phone without internet. On others with the Google app, what you say in English goes to Google while Thunai listens (not while the live chat is set to தமிழ்), until you pick "Only Thunai's own" in Settings › Speech to text. See [Google's speech to text](google-speech.md).

If you pick a Tamil voice marked "Needs internet" (see [The voice](voice.md#the-voice)), the Tamil it reads aloud goes to its maker. Nothing else that is read aloud is sent.

With "Look things up online" on, and only for a question that `web/WebQuestion.kt` finds fit for it, these words are sent, over HTTPS and without an account or key:

| Question | Goes to | What is sent |
|---|---|---|
| Facts ("who invented the transistor") | Wikipedia | the question's search words |
| News, or facts that change | Google News (and Wikipedia) | the question's search words |
| Weather | Open-Meteo | the town's name, then its position. Never the phone's own location. |
| Gold and silver | Bhavflow; for Chennai, the jewellers' own page (cwja.org.in) when Bhavflow has no new rate of theirs; Yahoo Finance if neither answers | the city's name. Without one, Chennai is asked for. The jewellers' page is read as it is, and nothing is sent with it. |
| Gold and silver ETFs | your Tickertape account if you connected it, Yahoo Finance otherwise | the funds' symbols |
| Prices of shares, indices, oil and Bitcoin | Yahoo Finance | the index or the company's name or symbol. This is the feed behind its website, without an official promise that it stays, and for personal use. |
| A company's price and numbers (P/E ratio, fundamentals) | your Tickertape account first, if you connected it; Screener.in for what it doesn't have; Yahoo Finance for the chart | the company's symbol. Screener.in's page is read as in a browser, for personal use. |
| A mutual fund's NAV | MFapi.in | the fund's name |
| Rates and events of the day (repo rate, IPOs, top gainers) | Google News | the search words. The headlines are shown as they are, without a model. |
| Which shares to buy | Screener.in or, if you connected it, your Tickertape account; Yahoo Finance; Google News | the names of the companies that are looked at. Never how long the money can stay. **The amount** goes only to Tickertape, if you connected it: as the highest price of one share to search for. |
| Sorting and filtering shares | your Tickertape account | the filters as codes (a trade, "P/E under 25"), the list and the order. For your own shares and watchlist, Tickertape's own names for them. For one company, its symbol. Never your question, and never how many you have or what you paid: gains and parts of your money are worked out on the phone. For the forecast, what is underperforming and how concentrated you are, only the request is sent, and Tickertape answers from what it already knows of your shares; the NIFTY 50's year comes from Yahoo Finance |
| The shares you own | the same services | the names of the companies. Never how many you have or what you paid. |
| Money rates | Frankfurter | the two currencies, not the amount |

The services also see the phone's internet address, as every website does. Never sent there: earlier messages, notes, voice, anything longer than 160 characters or with line breaks, code, links, e-mail addresses or long numbers, and questions with "my", "this" or board work in them, unless they start with "search for". Questions about a text you pasted or about an earlier message are not looked up either. Each answer shows what was sent, and names a source only if the answer came from it.

Models and updates come from Hugging Face and GitHub.
