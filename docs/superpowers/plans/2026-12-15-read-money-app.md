# Read Money: build the Android app, first version

## Context

The design is finished as files in the project, but `app/` is still the untouched starter project. You want to start building. This replaces the earlier "design only" rule.

The first version works fully on payments you add yourself. Automatic capture comes later, because Capture Test is still collecting real alerts on your S24+ until mid-January.

**The Figma problem does not block this.** I build from `docs/design/read-money-design.json` and its browser preview, which hold every screen. Finding why the plugin failed stays open as separate work.

## Decided

| Topic | Decision |
|---|---|
| First version | Everything but capture: Home, Transactions, Reports, Accounts, categories, encrypted storage, backup |
| App ID | `me.amitportfolio.readmoney` |
| Look and tabs | Passbook look, four tabs, light and dark, as designed |
| Calendar | Weeks start Monday, months on the 1st. Both can be changed in Settings |
| Storage | Phone only, encrypted, no internet permission |

**Approving this plan also approves:**

1. **The Paid with field** on each payment: Google Pay, Paytm, Samsung Pay, without an app, or not known. The payment-app comparison is impossible without it.
2. **A Git history on this PC**, with a commit after each working step. Nothing is uploaded. The folder has no history today, so a bad change could not be undone.
3. **Downloads:** the libraries below, the Anek Latin and Noto Sans fonts, and the Material Symbols icons. All come from Google, Maven Central or their official GitHub projects, and all have open licences.

## What the first version leaves out

| Left out | What you see instead |
|---|---|
| Setup, alert sources, review list, "alerts stopped", original alert text | Nothing. These rows and banners stay hidden until capture exists, so there are no dead buttons |
| Budgets and repeating payments | Nothing. They are Phase 2 |
| Refund links, transfer suggestions, learning categories from corrections | You choose the type and category yourself |

The report rules will already handle "needs review" and "held" payments, so adding capture will not change the reports.

## Technical base

| Part | Choice |
|---|---|
| Already in the project | Kotlin 2.2.10, Compose, Android Gradle Plugin 9.5.3. Versions stay as they are, so `capture-test` is unaffected |
| Database | Room 3.0.3 with SQLCipher 4.22.0, through SQLCipher's own Room 3 driver. Fallback: Room 2.8 |
| Code generation | KSP 2.3.15 |
| Navigation | Navigation 3 (1.2.2), with one back stack per tab |
| Settings | DataStore 1.2.1 |
| Long lists | Paging, for the transaction list only |
| Not used | Hilt, Ktor, Firebase, Coil, chart libraries |

```text
app/src/main/java/me/amitportfolio/readmoney/
  core/   money, periods, report rules. Plain Kotlin, no Android
  data/   database, key protection, settings, backup, repositories
  ui/     theme, components, then one package per screen
  ReadMoneyApp.kt   creates the shared objects in one place
```

- **Screens:** each has one ViewModel, one state object and a fixed list of actions (section 10 of the exploration document).
- **Tables:** Transaction, Category, Account, Merchant and MerchantAlias, as in section 11, plus Paid with. The alert tables arrive with capture, as a normal database upgrade.
- **Money:** whole paise everywhere, never decimals.

## Build stages

Each stage ends with a working app, passing tests and a commit.

### 1. Foundation
1. Start the Git history with the project as it is now.
2. Prove that Room 3 and SQLCipher work together on the Android 17 emulator. If they don't, switch to Room 2.8 before anything depends on it.
3. Change the app ID and package, turn off cloud backup and device transfer, and block the internet permission, as `capture-test` already does.
4. Create a random database key, protected by Android Keystore. It must work while the phone is locked, because capture will need that.
5. Add the colour tokens, type styles, fonts and icons from the design, then the four-tab shell.

### 2. Payments and backup
1. Shared components: amount text with Indian grouping, payment row, badges, chips, sheets, keypad, empty, loading and error states.
2. Add and edit a payment, payment details, delete with undo.
3. Transactions: grouped by day, search, and filters by category, bank, app and date.
4. Categories, and accounts and cards.
5. Home, with the month strip.
6. Back up, restore and delete everything. The file is encrypted with your password and checked in full before anything is replaced.

**You can start using the app after this stage.** Backup comes before real use on purpose.

### 3. Reports
Day, Week, Month and Custom, the same-days comparison, categories that open, what changed most, largest payments, and the category page.

### 4. Accounts
Banks and cards, payment apps, each source's own page, and "App not known" as its own part.

### 5. Finish
Dark theme, 200% text, TalkBack labels, reduced motion, speed with 20,000 payments, screenshot blocking in the release build, and the licences page.

## Sample data stays separate from yours

The debug build installs as a second app called **Read Money Sample**, with its own ID and data. Only that one can load the made-up ledger. The real app never contains it.

## Files

| Reused | For |
|---|---|
| `docs/design/sample-ledger.json` | 124 made-up payments with calculated figures. The report code must match every figure |
| `docs/design/read-money-design.json` | Exact wording, sizes and layout of each screen |
| `docs/design/figma-generator/` | Preview to compare the app against |
| `capture-test/src/main/AndroidManifest.xml` | Its internet block and backup settings |

| Changed | Why |
|---|---|
| `app/build.gradle.kts`, `gradle/libs.versions.toml`, `build.gradle.kts` | App ID, libraries, sample build |
| `app/src/main/AndroidManifest.xml`, `res/xml/*` | Backup off, internet blocked |
| `app/src/main/java/com/android/readmoney/*` | Replaced by the new package |
| `docs/superpowers/` | A copy of this plan, and the design document's status |

`capture-test/` is not touched.

## Checks

| Check | How |
|---|---|
| Report figures | Automatic tests against the ledger for Day, Week, Month and Custom. Both Accounts views must add up to the same total |
| Worked example | ₹1,300 spent and ₹48,700 net |
| Dates | Month ends, leap years, week start, unfinished periods |
| Encryption | On the emulator: the database cannot be opened without its key, and data survives a restart |
| Backup | Back up, erase, restore, compare every record. A wrong password or damaged file changes nothing |
| Main journeys | Automatic screen tests: add, edit, delete and undo, filter, switch periods, open a source |
| Look | Emulator screenshots beside the design preview, light and dark, at 360, 384 and 412 wide |
| Speed | Month report within 0.5 seconds with 20,000 payments |
| Privacy | The finished app's permission list has no internet access, and logs contain no amounts or names |

The emulator cannot prove everything. TalkBack, One UI and everyday speed need your S24+.

## What I need from you

- **After stage 2, before real use:** create a signing key in Android Studio. Android only accepts updates signed with the same key, so losing it means uninstalling the app and restoring from a backup. You choose the password and I never need it.
- **S24+ by USB** when you want it installed. I ask before installing anything on the phone.

## Can wait

- How often to remind you about backups. I will start with every 14 days, changeable in Settings.
- How long to keep alert text. It only matters once capture exists.
