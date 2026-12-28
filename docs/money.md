# Money

[Back to the README](../README.md)

Gold, shares, funds, and what to do with an amount. Thunai places no orders, and none of this is advice.

## Gold, shares and other money questions

- **Live numbers with their time:** temperature, NIFTY, SENSEX, shares, mutual funds, gold, silver, oil, Bitcoin and money rates come straight from free sources, never from the model. When a source has no answer, or there is no internet, the app says so.
- **Companies on the stock market:** "What is ITC current price?", "P/E ratio of Infosys", "Tata Motors fundamentals", then just "and its dividend?" or "What about TCS?". The answer is short, so that it can be said aloud, and a card under it shows the price chart (1 month to 5 years), the fundamentals, a few common checks, growth, sales and profit by year, and who owns the shares.

No number in these answers comes from a model, and each has its time.

- **Gold and silver** (`web/GoldRate.kt`): the rate that the city's association of jewellers has on its board today, as [Bhavflow](https://bhavflow.com) shows it, for the carat, weight and city that were asked for. Chennai's jewellers publish 22 and 18 carat; 24 carat is worked out from 22, and the answer says so. A city without a rate of its own gets Bhavflow's rate for all of India (open data, CC BY 4.0). On a day when Chennai's jewellers put up nothing new, as on a Sunday, Bhavflow has only its own estimate, which is below what the shops ask; then the rate still on [the association's own page](https://www.cwja.org.in/) is given, with its date, if it is at most five days old and close to the estimate. That page says all rights are reserved and has no terms; it is read for one figure, when you ask, and named. Only when nothing answers is the world price given, and called that: it is lower, because it is without Indian duty.
- **Gold and silver ETFs** (`web/Etf.kt`): "gold ETF price" is the price of one unit of the funds on the NSE, in a table, not the price of a gram. From Tickertape if connected, else Yahoo Finance.
- **Companies** (`web/Stocks.kt` for the questions, `web/StockData.kt` for the answers): with a Tickertape account connected, the price and the numbers come from Tickertape first. The chart is from Yahoo Finance, and what Tickertape doesn't have (such as who owns the shares) from the company's public page at Screener.in. Without an account, price and chart are from Yahoo Finance and everything else from Screener.in. "Usual P/E" is an estimate: each week's price of five years by the profit per share of the last full year at that time, and of these the middle one. The checks are common rules of thumb (return on equity and capital from 15%, growth from 10% a year, debt up to half of the owners' money, interest covered 3 times), not advice.
- **Names:** `web/Companies.kt` lists more than 200 companies by the names people say, so that "ITC current price" is understood without the word "share". Others are found when "share" or "stock" is said. Add a line there for more. "Tata Motors" gives both companies that it became in 2025. The microphone writes "I2C" for "ITC"; with a word like "share price" next to it, ITC is meant.
- **Not used:** the NSE's own website, because its terms forbid reading it automatically, and Google Finance, which shows an app only a page that checks for a browser.

The self-test asks about gold, shares and investing too.

## Investing an amount

"I want to invest 25,000 today", then "and for 1,000?", "only IT" or "without Infosys". Thunai analyses companies' numbers, judges today's price ("buy now", "fair price" or "wait"), and splits the money into whole shares. Some days the answer is to buy nothing.

"Any other stocks?", "another suggestion" or "வேற பங்கு சொல்லு" leaves out what the last answers picked and judges the next companies by the same rules. If no other one passes, Thunai says so and names the nearest with the price to wait for; the rules stay as they are.

"I want to invest 25k", "I have 1,000 rupees today, which stocks should I pick?" or "25 ஆயிரம் ரூபாய் முதலீடு செய்ய வேண்டும்". `web/Invest.kt` understands the question, `web/Planner.kt` works out the answer. No model has a say in it, and no company is written down as a pick: the numbers of the day decide. Thunai places no orders.

1. **The business.** The checks of a company's card, over years and for the last quarter. Out goes a company with a loss, a return on equity under 12%, debts of 1.5 times the owners' money or more (not for banks), 10% or more of the promoters' shares pledged, a last quarter with 15% less profit than a year before, profit that has been falling for years, a one-time gain or loss that hides the usual profit, a warning on Tickertape, fewer than 6 in 10 good checks, or too few numbers. So does one that none of the three ways of thinking below would choose. And one with news of the last 60 days about fraud, a regulator's probe or a new owner (`News`). News about leaders or a poorer outlook is shown. A CEO's character can't be measured.
2. **Today's price.** The P/E ratio against what was usual for this company in five years. Up to that: buy now. Up to 15% over it: fair. More: wait, with the price at which to look again. Without five years of prices, the P/E of its industry is used. A price more than 25% over its 60-day average, or a P/E over 60, also means wait. A metal or mining company is never more than fair: its P/E is lowest when metal prices are high. This says whether a price is fair, not when it will rise.
3. **The money.** One company of each industry (up to three if you ask for one or two industries yourself), in whole shares, 2 to 6 companies by the amount, and no more than 40% in one from ₹10,000 on. A fair price gets less than a good one. If too few companies are good and fairly priced, the rest of the money waits.

Money that is needed within three years gets no shares, but the advice to use a bank deposit.

**Three ways of thinking** are shown for each company, also where they disagree: low price first (after Anand Srinivasan), quality first (after [Warren Buffett](https://www.berkshirehathaway.com/2001ar/acq.html): steady earnings, good return on equity, little debt) and growth at a fair price (after Raamdeo Agrawal's [QGLP](https://www.motilaloswalmf.com/motilal-oswal-edge/qglp)). The limits (`Planner.views`) are this app's own; none of it is these people's advice. For Anand Srinivasan no published rules were found: the limits are ones that people who follow him use (P/E below 22, up to 25 for steady companies; banks up to 1.5 times book value).

**Where the numbers come from.** Without an account: the public pages of 27 well-known companies at Screener.in for the first answer, and more each time that you ask for others, 82 in all, listed by industry in `Sector`. When Screener.in wants it slower, Thunai waits a little and goes on with the companies that it got; the answer says how many those were. That list is where the search begins, not a list of good shares; change it there.

**With your Tickertape account** (Settings › Shares) the 500 biggest companies are searched, over the [server that Tickertape runs for AI apps](https://www.tickertape.in/mcp). You sign in on Tickertape's own page in your browser (OAuth 2.1 with PKCE), so Thunai never sees a password; [Signing in](sign-in.md) says how it finishes while the browser is in front. The amount that you want to invest is sent there as the highest price of one share to search for; see [What is sent](what-is-sent.md). It asks for the scope `market_data`, and for `portfolio` only if you choose "with my stocks"; never for `trade`. `Tickertape.READS` and `Tickertape.MINE` in the code are the whole list of tools it can call: seventeen, and all of them only read. The key is kept on the phone, locked by Android's key store, and is never logged. If Tickertape doesn't answer, Screener.in is used and the answer says so. The unit tests sign in at a small server of their own; no test signs in at the real one.

## Comparing companies

"Compare ITC and HUL" or "which is better, TCS or Infosys?" sets two or three companies side by side in a table: price, market cap, P/E and the usual P/E, P/B, returns on equity and capital, debt, dividend yield, growth, the price change of a year, pledged shares and the checks passed. A sentence above says who is ahead on what (`web/Compare.kt`). The numbers are the same as for one company, so this works without an account too.

## Sorting and filtering shares

This needs your Tickertape account. `web/Screen.kt` understands the question by code, Tickertape or the phone does the filtering and sorting, and no model has a say. Only English is understood.

| Say | What you get |
|---|---|
| "Top 10 stocks by ROE" | the Nifty 500, sorted |
| "IT stocks with P/E below 25 sorted by dividend yield" | filtered by trade and numbers |
| "Cheapest private bank stocks by P/B" | lowest first; a loss-making company has no P/E |
| "Large cap stocks near their 52 week low" | also mid and small caps, and Nifty 50, 100, Midcap 100, Smallcap 100, or "all stocks" |
| "Debt free stocks with no pledged shares" | also "low debt", "profitable" |
| "Top gainers this week in Nifty 50 stocks" | also losers, today to 5 years |
| "Stocks where FII are buying" | also mutual funds and promoters, over 6 months |
| "Sort by dividend", "only IT", "with ROE above 20", "show more" | changes the list before |
| "Explain the first one" | that company's figures, scorecard, checklist and red flags |
| "Scorecard of ITC", "ITC dividend history", "Infosys filings" | one company |
| "Peers of Infosys", "compare ITC with its peers" | the company and those of its trade in a table |
| "PE under 15 in FMCG", "list the IT sector with PE under 25 and ROE above 20" | the word "stocks" isn't needed when a trade and a number for a ratio are said |
| "IT stocks by ROE as a table", or "show it in a table" after a list | the list as a table too |

With **your stocks** ("Connect, with my stocks"):

| Say | What you get |
|---|---|
| "Sort my stocks by P/E", "my stocks with ROE below 10" | your shares, filtered and sorted |
| "Sort my holdings by gain", "which of my stocks are in loss", "my stocks by value" | worked out on the phone from your price and count |
| "Sort my watchlist by dividend" | your Tickertape watchlists |
| "Show my saved screens", "run my value screen" | the screens that you saved on Tickertape |
| "Red flags in my stocks", "how diversified are my stocks", "sector split of my portfolio" | Tickertape's own answers |
| "What's the forecast for my portfolio?" | Tickertape's forecast for each share and for all of them, in a table |
| "Which of my stocks are underperforming?" | those below what you paid, and those behind the NIFTY 50 over the last year |
| "How concentrated is my portfolio?" | how much sits in the biggest holdings and industries, in a table (`web/Insights.kt`) |

**A filter for each group of trades** gives a table: "Nifty 50 stocks with P/E under 15 for FMCG, IT, pharma and consumer, and P/B under 1 for finance", or in short "apply the fundamental filters to Nifty 50", which means just those. It shows who passes, and in a trade where none does, the company that comes nearest.

**When nothing passes** any other list, the companies that come closest are shown: for each filter, those that pass the other filters and miss this one by the least.

**What can be sorted by:** price, market cap, P/E (also the industry's), P/B, price to sales, EV/EBITDA, dividend yield and growth, ROE, ROCE, return on assets, margins, debt to equity, current ratio, interest cover, sales and profit (and their growth), cash flows, returns from a day to 5 years, distance from the 52-week high and low, beta, volatility, RSI, traded shares, promoter, mutual fund, foreign and domestic holding (and pledges), and analysts' ratings and targets. Tickertape's screener has more, mostly for trading in futures and options; they can be added to `Metric`.

- **Without a number,** "low P/E" means that list's order; as a second wish it means under 20, "high ROE" above 15%, and so on. The answer always says the numbers that it used.
- **Which companies:** the Nifty 500, unless you name another list. A company without the figure that is sorted by is left out.
- **Tickertape Pro:** some of its figures and warnings may need it (it marks the default probability flag as Pro). This was tried only with a Pro account, and without Thunai's own sign-in.
- **Not read:** Tickertape's news (it didn't answer when tried), mutual funds and US shares.

## The shares you own

"Review my portfolio" or "which of my stocks should I check?". Thunai adds up what they are worth, shows where the money is, and says for each one "fine", "watch" or "review first", with the reason.

"Review my portfolio", "How are my stocks doing?" or "என் போர்ட்ஃபோலியோ எப்படி இருக்கு". `web/Holdings.kt` does all sums and gives the verdicts; no model has a say, and Thunai places no orders.

**What you own** comes from your Tickertape account, if you connected it "with my stocks". Otherwise write it: "My stocks: ITC 10 at 400, Infosys 5 at 1,500" in the chat, or one on each line in Settings › Shares, where a broker's list can be pasted too. The list stays on the phone, locked by Android's key store. Lines that weren't understood are shown.

**What the review has:** what was paid, today's value and the gain; the parts by industry and by size of the company; for each holding its last quarter against the same quarter a year before, its price against what was usual, its debts, and news of the last 60 days about its leaders, fraud, a change of owner or falling profit.

**The verdicts** (`Review.judge`) use the numbers of the day and this app's own limits:

- **Review first:** a loss in a year or in the last quarter, debts of 1.5 times the owners' money or more (not for banks), 25% less profit in the last quarter or worse, 10% or more of the promoters' shares pledged, a warning list, or serious news. It means "read why", not "sell".
- **Watch:** 10 to 25% less profit in the last quarter, falling profit over years, a return on equity under 10%, debts of 1 to 1.5 times, a price of more than 1.3 times the usual P/E, news about leaders or the outlook, fewer than half of its checks good, or 20% or more of all the money in this one company.
- **Fine:** none of these. **Can't tell:** too few numbers. A fund, as for gold, isn't judged.

Being on no warning list is never told as "no problems": such lists show no losses, debts or bad news.

**Plans know what you own.** An amount to invest doesn't go into a company that already has 10% of your money, or into an industry with 30% (`Planner.spare`), and the answer names what was left out for that. If you ask for one industry yourself, it is used.
