# Signing in at Tickertape

[Back to the README](../README.md)

You sign in on Tickertape's own page, in your phone's browser. So Thunai is behind another app for the whole sign-in, and Android treats apps there badly: it may end them, and Android 15 and later cut them off from the internet, though not from the browser on the same phone. This is how the sign-in finishes all the same. The code is `TapeLink.kt`, and `SignIn` in `web/Mcp.kt`.

1. **Connect** (Settings › Shares) tells Tickertape about this app, opens the sign-in page, and waits at an address that only this phone can reach (`http://localhost`, with a port of its own each time). A notification, "Waiting for your sign-in at Tickertape", keeps Thunai alive and online for that time, ten minutes at most.
2. When you allow Thunai, the browser brings a code to that address. Thunai changes it for a key, and only then does the browser's page say "Connected". Its button opens Thunai.
3. **If there is no internet at that moment**, the page says "Go back to Thunai now, and it finishes there". Thunai asks again each second, for three minutes.
4. **If Android ended Thunai meanwhile**, Android starts the wait again. If it doesn't, open Thunai: it shows the Shares page, which says to reload the browser's page, or lets you sign in again. After more than ten minutes it says that you have to sign in once more.

What stays the same: the code is useless without a secret that only Thunai has (PKCE), only the page that was opened for this sign-in is listened to (`state`), Thunai asks only to read, and no code or key is logged. What is needed to go on after the app was ended is kept in a file that Android's key store locks, and is deleted when the sign-in is over. The browser's page takes the code out of its address.

`tools/test-sign-in.sh` does all of this on a test phone, with its real browser and a stand-in for Tickertape's server (`tools/stand-in-tickertape.py`). Only a debug build can be pointed at the stand-in. No test signs in at the real Tickertape.
