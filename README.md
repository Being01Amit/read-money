# Read Money

A private expense manager for one person in India. Everything stays on the phone, encrypted. The app has no internet permission.

Payments are recorded from the alerts your banks and payment apps show, and earlier ones can be filled in from bank texts already on the phone. You can also add them by hand.

| Folder | What it is |
|---|---|
| `app/` | The app |
| `capture-test/` | Throwaway app that records which payment alerts the phone shows. Delete it when the test is over |
| `docs/` | Requirements, design and plans |

## Screens

From the [Figma design](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H/Read-Money-%E2%80%93-App-Design?node-id=1-3).

| Home | Transactions | Payment details | Add payment |
|---|---|---|---|
| <img src="docs/screens/home.png" width="200" alt="Home"> | <img src="docs/screens/transactions.png" width="200" alt="Transactions"> | <img src="docs/screens/payment.png" width="200" alt="Payment details"> | <img src="docs/screens/add-payment.png" width="200" alt="Add payment"> |

| Review | Reports | Categories | Accounts |
|---|---|---|---|
| <img src="docs/screens/review.png" width="200" alt="Review"> | <img src="docs/screens/reports.png" width="200" alt="Reports"> | <img src="docs/screens/categories.png" width="200" alt="Categories"> | <img src="docs/screens/accounts.png" width="200" alt="Accounts"> |

## Two versions of the app

| Version | Name on the phone | For |
|---|---|---|
| Debug | Read Money Sample | Trying things out. Its own data, and **Settings > Load sample payments** |
| Release | Read Money | Real payments. Screenshots are blocked |

## Set it up on the phone

Make a backup first if the app already holds payments: **Settings > Backup and data**.

1. Connect the phone by USB, choose **app** and the phone in Android Studio, and press Run. Installing over the old version keeps your payments.
2. Open the app. Tap **Turn on** in the message at the top of Home and follow the four steps. Step 2 opens the phone's page where you switch on **Allow notification access**.
3. If the switch is greyed out, open the app's settings page, tap the menu at the top, choose **Allow restricted settings**, and try again.
4. In step 4, add the app to **Never auto sleeping apps**.
5. For earlier payments, open **Settings > Find earlier payments**, choose how far back, and allow SMS when Android asks. You see a count before anything is saved.
6. In step 3, or under **Settings > Alert sources**, keep **Check bank texts** on and allow SMS. The app then finds a payment whose alert was missed.
7. Make a small payment. It should be on Home within a few seconds.

Only new emails can be read. Older ones would need internet access, and the app has none on purpose.

## When a payment is missing

Pull Home or Transactions down. With **Check bank texts** on and SMS allowed, the app also reads your allowed banks' texts when you come back to it, and every 15 minutes. Android can delay that while the phone saves battery, and it stops after **Force stop** until you open the app. Payments reported only by a payment app, a bank app, email or a chat message need the alert.

| Check | Where |
|---|---|
| Is it waiting for you? | **Review** on Home |
| Is the service connected? | **Settings > Alert sources** |
| Is it a bank the app does not know? Its texts stay unread until you allow it | **New sender** on the same page |
| Are bank texts being checked? | **Check bank texts** on the same page shows when it last ran |
| Did Android hide the alert? This happens while a one-time code from the same bank is still on screen | **Hidden by Android** on the same page. **Find earlier payments** can still read the text |

## Make the release version

Android accepts an update only if it is signed with the same key as the installed app. Keep the key and its password somewhere safe, outside this folder.

1. In Android Studio, choose **Build > Generate Signed App Bundle or APK**, then **APK**.
2. The first time, choose **Create new** and save the key file outside this folder.
3. Choose **release**. The finished file is in `app/release/`.
4. Install it over USB.

If the key is lost, back up in the app, uninstall it, install the new one and restore.

## Tests

| Command | Checks |
|---|---|
| `./gradlew :app:testDebugUnitTest` | Reading alerts, recognising duplicates, money, dates, reports against the sample ledger, backup encryption |
| `./gradlew :app:connectedDebugAndroidTest` | Encrypted database, upgrade from version 1, alerts to payments, past messages, filters, speed, main journeys. Needs an emulator. Run it on the emulator only: it erases the data of Read Money Sample |

Always open the release version once before using it. It is shrunk, so it can break where the debug version works.

## When a bank changes its wording

1. Add a made-up example to `AlertReaderTest`. Never use a real message.
2. Add or change the wording in `core/AlertReader.kt`, and raise `AlertReader.VERSION`. Alerts that showed no amount are then read again by themselves.

## Upgrading the database

Every version's table layout is saved in `app/schemas/`. When a table changes, raise the version in `Database.kt` and add an upgrade. Never turn on the option that erases data when an upgrade is missing.
