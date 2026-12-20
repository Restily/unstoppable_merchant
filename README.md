# Merchant Mode for Unstoppable Wallet

A cash register for shielded Zcash, built into [Unstoppable Wallet for Android](https://github.com/horizontalsystems/unstoppable-wallet-android). A shop enters a price in tenge, dollars or euros, the customer scans a QR code and pays in ZEC, and the phone says when the sale is paid.

- **Event:** Zcash Build Weekend, December 2026
- **Category:** Payments, Finance & Commerce
- **Challenge:** The Unstoppable Challenge (merchant payments, KZT prices)
- **License:** MIT, see [License](#license)

## 1. Team

| Name | Role |
| --- | --- |
| [Timur Davletkulov](https://www.linkedin.com/in/timur-davletkulov) | Developer |
| Dinar Gabdrafikov | Developer |

## 2. Project description

**The problem.** A café or a market stall that wants to take ZEC has to work out the amount from the rate by hand, show the same address to everyone, and look through the wallet's history to see who has paid. Handing the phone to a cashier also hands over the owner's money.

**Who it is for.** Small shops, cafés and stalls that price in KZT, USD or EUR, their cashiers, and the accountant who needs to see the sales.

**How it works**

1. The merchant enters a price, and the app turns it into ZEC at the current rate.
2. The app shows an invoice as a ZIP-321 QR code with a Zcash address of its own.
3. The customer scans it with a Zcash wallet that supports ZIP-321 and pays.
4. The app finds the payment on chain, shows "Payment seen" and then "Paid", and plays a sound.
5. A wrong amount or a late payment can be returned, and the sales can be exported as CSV.

### What works now

- A price in USD, EUR or KZT becomes an invoice with a ZIP-321 QR code: each invoice has its own Orchard address and a reference in the memo. Payment is always in ZEC at the rate locked when the invoice is made, from the market or typed by hand.
- The invoice follows the payment: waiting, seen in the mempool, paid at one confirmation (three for a large sale), underpaid, overpaid, expired or canceled. The customer has 15 minutes to pay; a payment sent in that time is still accepted for 5 more minutes, and an invoice does not expire while the wallet is behind the chain.
- Too much, too little or too late: the merchant can return the difference or the whole payment, or accept an underpayment. The cashier hears a sound when a sale is paid, and gets a notice when one is not paid in full. A sale paid in full can be returned too, when the customer brings the purchase back; it then no longer counts in the totals. The sales list shows how much was returned, and whether it was the difference or the whole payment. A refund opens the wallet's own send screen filled in, with a receipt in the encrypted memo that only the customer can read; its amount, address and memo cannot be changed there, because the memo is how the app knows a refund was made. A refund opens once the payment is three blocks deep, whatever the price, and is refused to the shop's own address.
- A bill can be split equally among up to 10 people, each paying an invoice of their own.
- The customer can add a tip before paying: 5%, 10% or any whole percent up to 100%. Tips are kept apart from the price: the details of a sale show the order amount and the tip on lines of their own.
- Sales by period with totals, exported as CSV.
- Merchant Settings, behind the wallet's passcode, set the currency a new sale starts in and the prices from which a sale waits for three blocks.
- Merchant Settings also show the wallet's viewing key for the accountant, behind the wallet's passcode and out of screenshots: it sees every payment but cannot spend. A copied key is marked sensitive and cleared from the clipboard after a while.

### Turning it on

Merchant Mode is off until it is turned on in Settings, and is then opened from the Zcash token page. While it is off, the wallet works as it does without this fork. Turning it on:

- adds Merchant Mode to the Zcash token page;
- requires the owner's passcode: a phone without one asks for it first, and the mode stays off if that is canceled;
- hides the balance, and from then on hides it again whenever the app goes to the background, unless the user set that in Security;
- hides the Markets tab, unless the user set that in App Settings.

Turning it off asks for the owner's passcode, ends cashier mode and takes all of this back; a hidden balance shows again with a tap. Sales and Merchant Settings are kept for the next time. A phone that already had cashier mode on when this switch was added starts with Merchant Mode on. In a watch wallet the switch is disabled and says why; a mode left on can still be turned off there when no other wallet is left.

### The owner's passcode

While Merchant Mode is on, a wallet always has a passcode: after a wallet is created or imported, and after the passcode was turned off, the app asks for one and cannot be used until it is set. It is the owner's passcode, which sending, Merchant Settings and cashier mode ask for.

### Cashier mode

The owner opens Merchant Settings (the gear icon, behind their passcode), turns on Cashier Mode and sets a cashier passcode. The app locks at once, so that it can be handed over. From then on:

- The cashier unlocks the app with their passcode and comes back to the Merchant Mode screen that was open, such as an invoice waiting for its payment. A screen that needs the owner's passcode is closed first, and when the owner left the phone outside Merchant Mode, the cashier gets the new sale screen of the active account's Zcash wallet. The owner's passcode always comes back to the screen that was open.
- The cashier creates invoices, splits bills, lets customers tip and sees sales paid. If Android closed the app in the meantime, it starts over from the new sale screen, and every invoice is still in the sales list.
- Leaving Merchant Mode, switching to a rate typed by hand, cancelling an invoice, accepting an underpayment, exporting sales and Merchant Settings (with the viewing key and turning cashier mode off) ask for the owner's passcode, which the app then calls the admin passcode. A typed rate stays within 10% of the market rate. While a cashier has the phone it holds for one sale only, and with no market rate to check it against it is refused.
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

### The accountant's key

Merchant Settings show the wallet's viewing key. Added as a watch wallet in another Zcash wallet (Manage Wallets, Watch Wallet, paste the Zcash UFVK), it shows every payment, received and sent, and cannot spend. A watch wallet has no Merchant Mode: invoices need the wallet's spending key to send refunds.

## 3. Zcash integration

**Why Zcash.** On a transparent chain, anyone who pays a shop that reuses its address can look up its other sales and its income. With shielded ZEC the customer sees their own payment and nothing else.

**What it uses**

- Shielded payments to Orchard receivers, with a new address for each invoice.
- [ZIP-321](https://zips.z.cash/zip-0321) payment requests as QR codes.
- Encrypted memos: the invoice's reference in a payment, and the receipt in a refund.
- The unified full viewing key, for the accountant.
- The Zcash Android SDK, in the [fork by Horizontal Systems](https://github.com/horizontalsystems/zodl-android-wallet-sdk) that the wallet uses, which syncs through a lightwalletd server.

**Network.** The `zcashTestnet` build uses Zcash testnet, and the other builds use mainnet. Please review it on testnet. Payments are not simulated on either.

**What Zcash guarantees.** Amounts, memos and both sides of a payment are encrypted on chain. Each invoice has an address of its own with an Orchard receiver only, so a customer cannot link two sales, and a payment to it is always shielded. The viewing key that shows every sale without being able to spend is part of the protocol.

**What the app does.** Matching payments to invoices, the price, the statuses, refunds and cashier mode. Nothing on chain enforces them.

**What depends on others.** The wallet's lightwalletd server supplies the blocks. The wallet's price service supplies the ZEC rate, and the [National Bank of Kazakhstan](https://nationalbank.kz/) the KZT rate.

**What stays private**

- On the phone: the sales history. Addresses and the names of orders in it are encrypted with the device keystore. Deleting the wallet deletes its sales, which the app asks to confirm, and they are not part of the wallet's backup, so export them first.
- Seen by others: the Zcash server the wallet is connected to sees the phone's IP address and is trusted for the blocks it hands over: a confirmation counts once the wallet has scanned its block, not when the server names a height; the price service and, for KZT, the National Bank's site see that a rate was asked for, never an amount.

## 4. Installation

**Prerequisites**

- JDK 17 or newer (the one inside Android Studio works) and the Android SDK, with `ANDROID_HOME` set.
- A phone or an emulator with Android 9 or newer, an ARM processor (an ARM64 image for an emulator) and a screen lock: the app does not run without one.
- Python 3, only for the translation check.

**Dependencies.** Gradle downloads all of them, itself included. Their versions are in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

**Steps**

    git clone https://github.com/Restily/unstoppable_merchant.git
    cd unstoppable_merchant
    ./gradlew :app:assembleBaseZcashTestnet
    adb install -r app/build/outputs/apk/base/zcashTestnet/app-base-zcashTestnet.apk

This installs a separate app with wallets of its own, next to any Unstoppable Wallet already on the phone.

## 5. Running the project

**Configuration.** Merchant Mode needs no keys or accounts.

1. Open the app, create a wallet and add Zcash to it.
2. Get testnet ZEC (TAZ) for a second wallet, which plays the customer, from a faucet such as [fauzec.com](https://fauzec.com/).
3. Turn on Merchant Mode in Settings. The app asks for a passcode if it has none.
4. Open the Zcash token page and tap Merchant Mode.

## 6. Testing

**Automated checks**

    ./gradlew :walletkit-chain-zcash:testDebugUnitTest :walletkit:testDebugUnitTest :app:testBaseDebugUnitTest
    ./gradlew detekt :architecture-tests:test
    python .github/scripts/check_translations.py

Expected: both Gradle commands end with `BUILD SUCCESSFUL`, and the last one prints `All strings are translated.`

**The main use case by hand, on testnet**

| Step | Expected result |
| --- | --- |
| Open Merchant Mode and wait until the wallet has synced | The new sale screen |
| Enter a price and tap Create Invoice | A QR code, the amount in ZEC and the time left to pay |
| Pay the code from the second testnet wallet | "Payment seen", then "Paid" with the next block, with a sound |
| Pay another invoice with less or more than it asks for | An offer to accept what came, or to return it to a scanned address |
| Open Sales (the list icon) | The totals of the period and the CSV export |

## 7. Project limitations

**Incomplete features**

- Several waiters, each on their own phone, with one sales history: it takes a server that hands out the invoice addresses and gathers the sales, which this app does not have.
- Returning an overpayment automatically, without the merchant confirming the send.

**Known issues and assumptions**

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

## 8. Existing work and AI assistance

- **Existing work:** [Unstoppable Wallet for Android](https://github.com/horizontalsystems/unstoppable-wallet-android) by Horizontal Systems, MIT licensed, taken at commit `7427c0698` of 18 December 2026. The wallet itself comes from there: keys, sync with the Zcash Android SDK, the send screen, the passcode, the design components and the price service.
- **The team's contribution:** Merchant Mode, which is everything described above. This fork's own commits start on 19 December 2026. `git diff 7427c0698` shows all of them together; most of the code is in [`modules/merchant`](walletkit-chain-zcash/src/main/java/io/horizontalsystems/walletkit/modules/merchant).
- **AI assistance:** most of the code, tests, translations and documentation of this fork was generated with an AI coding assistant.

## 9. Submitted version and demo

- **Repository:** https://github.com/Restily/unstoppable_merchant
- **Version:** the commit given in the submission form, on the `main` branch.
- **Demo video:** the Telegram link given in the submission form.
- **Application URL:** not applicable, because this is an Android app that is built from source.

## License

MIT, see [`LICENSE`](LICENSE), the same as the wallet it is built on.
