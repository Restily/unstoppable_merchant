# Unstoppable Wallet

We dream of a world… A world where private property is untouchable and market access is unconditional.

That obsession led us to engineer a crypto wallet that is equally open to all, lives online forever and unconditionally protects your assets. Only the user is in control of the money.

Unstoppable is a powerful non-custodial multi-wallet for Bitcoin, Ethereum, Binance Smart Chain, Avalanche, Solana, Zcash, The Open Network several and other blockchains. It provides non-custodial crypto storage, on-chain decentralized swaps, institutional grade analytics for cryptocurrency markets, extensive privacy controls and human oriented design. 

It is built with care and adheres to best programming practices and implementation standards in cryptocurrency world. Fully implemented on Kotlin.

More at [https://unstoppable.money](https://unstoppable.money)

## Merchant Mode (this fork)

A cash register for shielded ZEC inside the wallet. It is off until it is turned on in Settings, and is then opened from the Zcash token page.

**Turning it on**

Settings has a Merchant Mode switch. While it is off, the wallet works as it does without this fork. Turning it on:

- adds Merchant Mode to the Zcash token page;
- requires the owner's passcode: a phone without one asks for it first, and the mode stays off if that is canceled;
- hides the balance, and from then on hides it again whenever the app goes to the background, unless the user set that in Security;
- hides the Markets tab, unless the user set that in App Settings.

Turning it off asks for the owner's passcode, ends cashier mode and takes all of this back; a hidden balance shows again with a tap. Sales and Merchant Settings are kept for the next time. A phone that already had cashier mode on when this switch was added starts with Merchant Mode on. In a watch wallet the switch is disabled and says why; a mode left on can still be turned off there when no other wallet is left.

**What it does**

- A price in USD, EUR or KZT becomes an invoice with a ZIP-321 QR code: each invoice has its own Orchard address and a reference in the memo. Payment is always in ZEC at the rate locked when the invoice is made, from the market or typed by hand.
- The invoice follows the payment: waiting, seen in the mempool, paid at one confirmation (three for a large sale), underpaid, overpaid, expired or canceled. The customer has 15 minutes to pay; a payment sent in that time is still accepted for 5 more minutes, and an invoice does not expire while the wallet is behind the chain.
- Too much, too little or too late: the merchant can return the difference or the whole payment, or accept an underpayment. The cashier hears a sound when a sale is paid, and gets a notice when one is not paid in full. A sale paid in full can be returned too, when the customer brings the purchase back; it then no longer counts in the totals. A refund opens the wallet's own send screen filled in, with a receipt in the encrypted memo that only the customer can read; its amount, address and memo cannot be changed there, because the memo is how the app knows a refund was made. A refund opens once the payment is three blocks deep, whatever the price, and is refused to the shop's own address.
- A bill can be split equally among up to 10 people, each paying an invoice of their own.
- The customer can add a tip before paying: 5%, 10% or any whole percent up to 100%. Tips are kept apart from the price.
- Sales by period with totals, exported as CSV.
- Merchant Settings, behind the wallet's passcode, set the currency a new sale starts in and the prices from which a sale waits for three blocks.
- Merchant Settings also show the wallet's viewing key for the accountant, behind the wallet's passcode and out of screenshots: it sees every payment but cannot spend. A copied key is marked sensitive and cleared from the clipboard after a while.

**What comes from Zcash, and what from the app**

- From Zcash: amounts, memos and both sides of a payment are encrypted on chain. Each invoice has an address of its own with an Orchard receiver only, so a customer cannot link two sales, and a payment to it is always shielded. The viewing key that shows every sale without being able to spend is part of the protocol.
- From the app: matching payments to invoices, the price, the statuses, refunds and cashier mode. Nothing on chain enforces them.
- Stays on the phone: the sales history. Addresses and item names in it are encrypted with the device keystore. Deleting the wallet deletes its sales, which the app asks to confirm, and they are not part of the wallet's backup, so export them first.
- Seen by others: the Zcash server the wallet is connected to sees the phone's IP address and is trusted for the blocks it hands over: a confirmation counts once the wallet has scanned its block, not when the server names a height; the price service and, for KZT, the National Bank's site see that a rate was asked for, never an amount.

**Build and try it**

The `zcashTestnet` build type puts the Zcash wallet on testnet in a separate app:

    ./gradlew :app:assembleBaseZcashTestnet
    adb install -r app/build/outputs/apk/base/zcashTestnet/app-base-zcashTestnet.apk

Only ARM ABIs are packaged, so use an ARM phone or an arm64 emulator. Get testnet ZEC from a faucet, turn on Merchant Mode in Settings, open the Zcash token page and tap Merchant Mode.

**The owner's passcode**

While Merchant Mode is on, a wallet always has a passcode: after a wallet is created or imported, and after the passcode was turned off, the app asks for one and cannot be used until it is set. It is the owner's passcode, which sending, Merchant Settings and cashier mode ask for.

**Cashier mode**

The owner opens Merchant Settings (the gear icon, behind their passcode), turns on Cashier Mode and sets a cashier passcode. The app locks at once, so that it can be handed over. From then on:

- The cashier unlocks the app with their passcode and always lands on the new sale screen of the active account's Zcash wallet; whatever the owner left open above it is closed. The owner's passcode opens the wallet as usual, and Merchant Mode from the Zcash page.
- The cashier creates invoices, splits bills, lets customers tip and sees sales paid. An invoice that was open when the phone locked is still in the sales list.
- Leaving Merchant Mode, switching to a rate typed by hand, cancelling an invoice, accepting an underpayment, exporting sales and Merchant Settings (with the viewing key and turning cashier mode off) ask for the owner's passcode. A typed rate stays within 10% of the market rate. While a cashier has the phone it holds for one sale only, and with no market rate to check it against it is refused.
- A refund starts with the cashier: "Return the Difference" scans the customer's code. The send screen opens filled in, and its Send button asks for the owner's passcode, so the owner checks the address and the amount they approve. While cashier mode is on, every send asks for it, the Private tab and the balance are not on the send screen, and the owner's contacts and recent addresses are not shown.
- Fingerprint and face unlock are off while cashier mode is on: any finger enrolled on the phone would count as the owner's.
- The owner's session ends as soon as the app is left, whatever the auto-lock time.
- Wrong passcodes stay counted when the cashier unlocks the app, so the cashier cannot guess the owner's without a limit: after five, each further guess costs at least five minutes.
- Links that would open a send screen are ignored while cashier mode is on. WalletConnect requests wait and show once cashier mode is off.

Limits of this mode:

- Only the app's navigation keeps the cashier in Merchant Mode. The cashier's passcode opens the owner's wallets, and a phone the owner hands over unlocked, outside Merchant Mode, is not protected.
- The cashier opens the wallets at the level where cashier mode was turned on: turned on in a duress session, it opens the duress wallets.
- Wrong cashier passcodes count toward the app's lockout, and only the owner's passcode clears them, so a cashier's typos can lock the app for five minutes.
- If the active account has no Zcash wallet (the owner switched accounts or hid Zcash), the cashier's passcode opens nothing.

The spending key stays on the phone; the owner's passcode is what keeps it from the cashier. The cashier's passcode is kept as the owner's is, encrypted with the device keystore. It may not be one that already unlocks the wallet, and no owner or duress passcode may be set equal to it later. A cashier passcode set with an earlier build of this branch has to be set again.

**The accountant's key**

Merchant Settings show the wallet's viewing key. Added as a watch wallet in another Zcash wallet (Manage Wallets, Watch Wallet, paste the Zcash UFVK), it shows every payment, received and sent, and cannot spend. A watch wallet has no Merchant Mode: invoices need the wallet's spending key to send refunds.

**Next steps**

- Several waiters, each on their own phone, with one sales history: it takes a server that hands out the invoice addresses and gathers the sales, which this app does not have.
- Returning an overpayment automatically, without the merchant confirming the send.

**Tests**

    ./gradlew :walletkit-chain-zcash:testDebugUnitTest
    ./gradlew detekt :architecture-tests:test
    python .github/scripts/check_translations.py

Each command should end without a failure. To try the whole path by hand, on testnet:

1. Turn on Merchant Mode in Settings, open the Zcash token page, tap Merchant Mode and wait until the wallet has synced.
2. Enter a price and tap Create Invoice. The code shows the amount in ZEC and the time left to pay.
3. Pay the code from a second testnet wallet. The invoice turns to "Payment seen", and to "Paid" with the next block, with a sound.
4. Pay another invoice with less or more than it asks for. It offers to accept what came, or to return it to a scanned address.
5. Open Sales (the list icon) to see the totals and export them.

**Limitations**

- Merchant Mode never spends by itself: a refund is confirmed by the merchant on the send screen.
- Nothing runs in the background. Payments are matched while a Merchant Mode screen is open, and on the next opening for those that came while it was closed.
- A sale counts as paid at one confirmation, and from about 50 US dollars (₸25 000, €50; the owner changes this in Merchant Settings) only at three, about four minutes: a payment one block deep can still be undone by a reorganization of the chain. A reorganization deeper than that is not detected, and a payment that a reorganization removes after the sale was paid stays counted.
- The market rate is taken from the wallet's price service for as long as that service does not call it outdated, which can be up to about an hour, and it is not checked against a second source. The KZT rate goes through USD at the official rate of the National Bank of Kazakhstan, which can be a few days old. If the bank's site does not answer, its last rate is used until it is more than five days old.
- A shielded payment does not show its sender, so a refund needs the customer's address. It is only ever scanned off the customer's phone at the counter (or pasted): never taken from a memo, which anyone who saw the invoice's code could write.
- A transaction that names several invoices counts for none of them, since the wallet knows only its total. It is still in the wallet's own history. When one person pays a whole split bill to one part's code, that part shows as overpaid by the others' shares.
- The time to pay and "paid late" go by the phone's clock (the block's time for a payment first seen in a block). A phone with a wrong clock gets these wrong.
- A refund counts as sent from the moment the wallet lists it, before it is in a block; if it expires unmined, it is due again. Two refund screens opened one after the other, before either is sent, offer the same amount.
- The viewing key shows outgoing payments too, and it cannot be revoked once given.
- Prices are those of mainnet ZEC, also on testnet.
- The refund receipt is in English.

**Existing work and AI assistance**

- Existing work: [Unstoppable Wallet for Android](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems, MIT licensed, taken at commit `7427c0698` of 18 December 2026. The wallet itself comes from there: keys, sync with the Zcash Android SDK, the send screen, the passcode, the design components and the price service.
- Made in this fork: Merchant Mode, which is everything described above. `git diff 7427c0698` shows all of it; most of it is in `walletkit-chain-zcash/src/main/java/io/horizontalsystems/walletkit/modules/merchant/`.
- AI assistance: the code, tests, translations and this section were written with Claude Code. Commits it made carry the author name `Claude` or name it as co-author.

## Supported Android Versions

Devices with Android versions 8.1 and above

## Download

[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png"
     alt="Get it on F-Droid"
     height="80">](https://f-droid.org/packages/io.horizontalsystems.bankwallet/)
[<img src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png"
     alt="Get it on Google Play"
     height="80">](https://play.google.com/store/apps/details?id=io.horizontalsystems.bankwallet)
[<img src="docs/images/badge_obtainium.png"
     alt="Get it on Obtainium"
     height="80">](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/horizontalsystems/unstoppable-wallet-android)

## Source Code

[https://github.com/horizontalsystems/unstoppable-wallet-android](https://github.com/horizontalsystems/unstoppable-wallet-android)

## License

This wallet is open source and available under the terms of the MIT License.
