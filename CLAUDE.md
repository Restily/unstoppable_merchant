# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

@AGENTS.md

AGENTS.md (imported above) is upstream's file and holds the project's rules: module layout, patterns,
UI work, translations, test requirements, commit and pull request style. This file adds only what it
leaves out: exact commands, how the layers connect at runtime, and what this fork adds.

## Commands

Gradle needs a JDK 17 or newer. If `java` is not on the PATH, use the one inside Android Studio
(Git Bash on Windows):

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
```

`app` has flavors (`base`, `fdroid`, `fdroidCi`, `ci`), the library modules have none, so the task
names differ:

```bash
./gradlew :app:assembleBaseDebug                      # mainnet dev build (…bankwallet.dev)
./gradlew :app:assembleBaseZcashTestnet               # Zcash testnet build (…bankwallet.testnet)

./gradlew :app:testBaseDebugUnitTest                  # unit tests of app
./gradlew :walletkit:testDebugUnitTest                # unit tests of a library module
./gradlew :walletkit-chain-zcash:testDebugUnitTest

# One class or one method
./gradlew :walletkit-chain-zcash:testDebugUnitTest --tests "*InvoicePaymentMatcherTest"
./gradlew :app:testBaseDebugUnitTest --tests "*NavPagesSerializableTest.allNavPagesHaveSerializers"

./gradlew detekt :architecture-tests:test             # static analysis, compiles no app code
python .github/scripts/check_translations.py          # the check CI runs on every pull request
```

APKs land in `app/build/outputs/apk/base/<buildType>/`. Only ARM ABIs are packaged, so use an ARM
phone or an arm64 emulator. The app refuses to run on a device without a screen lock.

Two tests in `app` guard changes made in other modules, so run `:app:testBaseDebugUnitTest` after
touching a chain plugin or adding a page:

- `ChainBehaviorParityTest` compares what the chain plugins answer with
  `app/src/test/resources/chain-behavior-parity.txt`. After an intended change, regenerate the file
  with `--tests "*ChainBehaviorParityTest*" -PupdateParityFixture=true` and review its diff.
- `NavPagesSerializableTest` checks that every `HSPage` can be serialized.

## How the layers connect

**Startup.** `App` in `walletkit` is the composition root: an abstract `Application` whose
`onCreate()` builds every manager. `MainApp` in `app` extends it and supplies the two things
`walletkit` cannot know: `AppConfigProvider`, which wraps `BuildConfig`, and the chain plugins, put
into `ChainRegistry`. A build-time setting therefore passes through `app/build.gradle.kts`,
`AppConfigProvider` and `IAppConfigProvider` before `walletkit` can read it.

**Chains.** `walletkit` never names a chain module. It asks `ChainRegistry[blockchainType]` for a
`ChainPlugin`, an interface of optional hooks with defaults: adapters, address validation, pages,
settings rows, extra cells on the token page. Look for a fitting hook there before adding a
`when (blockchainType)`. Registration order in `MainApp` is significant, see its comments.

**From wallet to adapter.** `WalletManager` publishes the active wallets, `AdapterManager` creates
and starts one adapter for each through `AdapterFactory` and the plugin's `createAdapter`, and
announces them on `adaptersReadyFlow`. Adapters are replaced while the app runs (node switch,
rescan), so long-lived code follows `adaptersReadyFlow` and does not keep an adapter.

**Navigation.** A screen is an `HSPage` (Navigation 3) opened through `HSNavigation`. The back stack
is saved with the activity state, so a page and everything in its constructor must be
`@Serializable`. `contentKey()` identifies its ViewModel store and defaults to the class name:
override it when two instances of one page can be on the stack. Pages also declare their own
security (`screenshotEnabled`, `requireAuthorization`, `accessibleWhileLocked`).

**Database.** A schema change in `AppDatabase` takes a version bump, a `Migration<from>To<to>` in
`core/storage/migrations/` and its entry in the list in `AppDatabase`. Schemas are not exported, so
nothing checks the migration against the entities at build time. Columns with sensitive text use
`SecretString`, which is stored encrypted.

**Secrets.** `docs/CRYPTO_GUIDELINES.md` says where keys and phrases may and may not go; `.semgrep.yml`
holds the matching rules.

## What this fork adds

The `merchant-mode` branch, cut from upstream's `develop`, turns the Zcash wallet into a cash
register: a price in USD, EUR or KZT becomes an invoice with a ZIP-321 QR code, and the app reports
when it is paid. The fiat currency only sets the price; payment is always in ZEC. What a customer paid
too much, too little or too late can be returned, and sales can be exported as CSV.

The code is in `walletkit-chain-zcash`, under `modules/merchant/`. It is opened from the Zcash token
page through `ChainPlugin.TokenBalanceExtraCells`, once the user has turned it on in Settings. The invoice table, the ZIP-321 parsing and the
strings are in `walletkit`.

- **Off by default.** `MerchantModeManager` in `walletkit` holds the switch. Whatever Merchant Mode
  changes outside its own pages (the mandatory passcode, the hidden balance, the hidden Markets tab)
  must follow it: with the switch off, the wallet behaves like upstream's.
- **It never spends.** Invoices see the wallet through `IZcashInvoiceAdapter`, which has nothing that
  spends. A refund (`InvoiceRefund`) asks the wallet for the fee and then opens the wallet's own send
  screen filled in and locked (`Prefill.isLocked`), where the merchant confirms it. Keep it that way.
- **A refund needs the customer's address.** A shielded payment does not show its sender. The address
  is scanned off the customer's phone at the counter (or pasted), never taken from a memo, which anyone
  who saw the invoice's code could write, and a transparent one is refused. A sent
  refund is recognized by its memo, `Refund INV-…`, which is why the send screen locks it; one that is
  stored goes away only when the wallet reports it as expired, so that a rescan cannot lead to a second
  refund. It waits for three confirmations whatever the price, because it is paid from all the wallet
  holds.
- **One address per invoice.** Each invoice gets a new address with an Orchard receiver only.
  `InvoicePaymentMatcher` matches by address first and by the `INV-…` reference in the memo only when
  the address is unknown. A transaction that names several invoices counts for none, because the
  wallet knows only its total.
- **Nothing runs in the background.** `MerchantInvoiceService` derives status from the wallet's
  transactions while a Merchant Mode screen is open and catches up on reopening.
- **Received money wins.** `InvoiceStatus` puts a payment above expiry and cancellation, and an
  incomplete sync never lowers a stored amount. "Paid" means one confirmation, for the price or for
  the smaller amount the merchant accepted.
- **Amounts** are stored in zatoshi and round up at six decimals of ZEC (`InvoiceAmount`), so the
  merchant is never asked to take less than the price.

- **The CSV** (`report/MerchantCsv`) keeps its column and status names in every language; only the
  separators follow the locale. It is not encrypted once it is exported.

**Testnet.** The `zcashTestnet` build type puts the Zcash wallet on testnet, in a separate app with
its own wallets. Every other chain in that app stays on mainnet. The network is fixed per build: take it from `walletZcashNetwork`, never from
`ZcashNetwork.Mainnet`. Prices shown there are those of mainnet ZEC. Use this build to try payments;
never clear or reinstall an app on a device without asking, because it may hold real wallets.
