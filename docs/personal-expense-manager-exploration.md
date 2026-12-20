# Personal Expense Manager – Product Exploration and Feasibility

**Status:** exploration, no implementation started
**Date:** 15 December 2026. All external facts were checked on this date.
**Target device:** Samsung Galaxy S24+, Android 17, One UI 9
**Market:** India, Indian rupees (₹)

### How to read this document

Statements are labelled so you can tell what is known from what is proposed.

| Label | Meaning |
|---|---|
| **[Fact S#]** | Read in the numbered source listed in the appendix |
| **[Project]** | Read in the existing Android project in this folder |
| **[Tested]** | Observed on an Android 17 emulator with made-up alerts, not yet on your phone |
| **[Decided]** | Chosen by you during this exploration |
| **[Recommendation]** | A technical or product proposal, with its reason |
| **[Assumption]** | Believed likely, not verified. Usually settled by the capture test |
| **[Open Q#]** | Needs your input. Listed in section 17 |

Every feature has one priority: **MVP** (needed for the first usable release), **Phase 2** (valuable after the MVP) or **Future** (optional or advanced).

"Phase 2" as a priority is not the same thing as step 2 of the roadmap. To avoid confusion, the build steps in section 15 are always written **Roadmap 0** to **Roadmap 7**.

---

## 1. Executive Summary

The app is feasible as a private, phone-only Android app with no running cost. It reads payment alerts as they appear in the notification shade, turns them into transactions, and reports spending by day, week and month.

It will not be a complete record on its own. Notifications are copies of messages that banks choose to send, not a connection to your bank account. The design therefore treats missing and uncertain alerts as normal, and makes correcting them quick.

**Four findings matter most:**

1. **Small payments are about to become harder to capture.** From 1 January 2027, Indian banks must send SMS only for electronic transactions above ₹500. Smaller ones are at the bank's discretion. Banks must still email every transaction when they hold your email address [Fact S1]. The app will read bank email notifications as well, with quick manual entry as the fallback [Decided].
2. **Android may hide some alerts.** Since Android 15, notifications in which a one-time code is detected are hidden from apps like this one [Fact S5]. On an Android 17 emulator, one unread code also hid later payment alerts from the same sender [Tested, 15 December 2026]. Your phone may behave differently, so it still has to be tested there.
3. **Samsung may stop the app.** Samsung puts background apps to sleep after about 3 days without use if they affect system health, and deep-sleeping apps do nothing until opened [Fact S10]. Setup must include the "Never sleeping apps" list.
4. **The proposed stack is larger than the app needs.** Kotlin, Jetpack Compose and Room fit well. Encrypted SharedPreferences is deprecated [Fact S20]. Neither Firebase database, nor Ktor, nor Coil has a job in the MVP.

**Recommendation:** start with a small capture test on your phone before building the app itself (Roadmap 0). Start it before 1 January 2027, so it records alerts both before and after the SMS change. Its result decides whether notification capture alone is good enough.

---

## 2. Product Vision and Objectives

### Vision

A private record of your own spending that mostly fills itself in, tells you plainly where the money went, and never shows an advert, asks for a subscription or sends your data anywhere.

### Target user

One person: you, on one phone. There are no shared wallets, no second user and no support for other people's devices.

### Objectives

| # | Objective | Proposed measure [Recommendation] |
|---|---|---|
| O1 | Record spending with little typing | At least 90% of payments above ₹500 captured without typing |
| O2 | Be trustworthy | At least 98% of auto-saved transactions have the right amount and direction |
| O3 | Make corrections quick | Any wrong or incomplete transaction fixed in three taps or fewer |
| O4 | Answer "where did my money go?" | Day, week and month reports available offline |
| O5 | Keep data private | No internet permission in the app, and an encrypted database |
| O6 | Cost nothing to run | No paid or metered service in the MVP |

These targets are proposals. Roadmap 0 provides the first real numbers to check them against.

### Primary use cases

1. You pay a shop. The app records it without being opened.
2. You open the app in the evening, clear two uncertain items, and see today's total.
3. You pay ₹40 for tea, no alert arrives, and you add it in a few seconds.
4. At month end you compare spending by category with last month.
5. You change phones and restore everything from your backup file.

### Not goals

- Being a complete bank statement or an accounting system
- Making payments or moving money
- Tracking investments or account balances
- Publishing on Google Play

---

## 3. Problem Statement and Proposed Solution

### Problems

| Problem | Evidence |
|---|---|
| Free apps can carry adverts | Money Manager's listing is marked "Contains ads", and removing them is a paid feature [Fact S35] |
| Useful automation is often paid | Spendee reserves bank connection and automatic categorisation for its Premium plan [Fact S40] |
| Typing every purchase is tedious, so records go stale | Your brief |
| Financial data leaves the phone | Both apps declare that they may collect financial information [Fact S36, S39] |
| Bank alerts are scattered across SMS, UPI apps and email | Your alert sources [Decided] |

### Proposed solution

| Need | Response |
|---|---|
| No adverts or subscription | Personal build with no adverts, accounts or paid services |
| Control over data | Everything is stored on the phone, encrypted |
| Little typing | Payment notifications become transactions automatically |
| Accuracy despite messy alerts | Confidence levels, a review inbox and fast editing |
| Useful reports | Day, week and month views calculated on the phone |

### Should you build this, or use something that exists?

A close match exists. **PennyWise** is an open-source Android app that turns bank SMS into transactions, and can also suggest transactions from the notifications of apps you pick. Its licence is AGPL v3, it needs Android 8 or later, and its F-Droid and IzzyOnDroid builds unlock every paid feature for free [Fact S42].

| | Use PennyWise | Build your own |
|---|---|---|
| Time to first use | Immediate | After Roadmap 5 |
| Bank formats | Many already supported | Only those you add |
| Main input | SMS, so payments of ₹500 or less are exposed to the January 2027 change [Assumption] | SMS, UPI app and email alerts together |
| Permissions | Needs SMS access [Fact S42] | Notification access only |
| Control | Limited to its options | Complete |
| Upkeep | Done by others | Done by you |

**[Recommendation]** Build your own, because you asked for full control and email coverage. Run PennyWise alongside the capture test as a benchmark: if it already does everything you want, you will have saved the effort. Do not copy its source code unless you are willing to accept the AGPL's terms.

---

## 4. Reference Application Analysis

Both apps were studied through their Google Play listings for India, their Data safety pages and their official websites. Neither app was installed or tested, so behaviour beyond those pages is not claimed. "Not stated" means the pages did not mention it. It does not mean the feature is missing. Money Manager's help site refused access.

### Overview

| | Money Manager Expense & Budget | Spendee |
|---|---|---|
| Developer | Realbyte Inc. | SPENDEE a.s. |
| Rating and downloads | 4.7, 10M+ | 4.3, 1M+ |
| Listing updated | 9 December 2026 | 5 December 2026 |
| Adverts | Marked "Contains ads" | No such label shown |
| Payment model | In-app purchase removes adverts and lifts limits | Free, Plus and Premium plans |
| Price | Not stated on the listing | Plus $2.49 a month or $27.99 a year; Premium $5.99 a month or $35.99 a year (US prices) |
| Sources | S35, S36, S37 | S38, S39, S40, S41 |

### Features compared

| Capability | Money Manager | Spendee | This app |
|---|---|---|---|
| Manual entry | Yes | Yes, in all plans | **MVP** |
| Automatic capture | Not described, though Data safety says SMS or MMS may be collected | Google Wallet payments log themselves; release notes also mention bank texts | **MVP**, from notifications |
| Bank connection | Not stated | Premium only, through Salt Edge and Plaid | Not planned |
| Automatic categories | Not stated | Premium only | **MVP** |
| Accounts | Yes, double-entry; 15 assets in the free version | One cash wallet when free, unlimited when paid | **MVP**, no limit |
| Transfers between own accounts | Yes | Left out of day totals | **MVP** |
| Credit cards | Settlement date and outstanding amount | Cards can be a wallet | **MVP** for spending only |
| Refunds | Not stated | Release notes say refunds are no longer logged as spending | **MVP** |
| Budgets | Yes, with graphs | Total only when free, unlimited when paid | **Phase 2** |
| Recurring payments | Yes | Yes, with a bill calendar | **Phase 2**, detection only |
| Statistics | By category and month to month | Charts, plus upcoming income and bills | **MVP** |
| Search | Yes, including tags | By category, wallet or label | **MVP** |
| Quick entry | Bookmarks and home screen widgets | Home screen widgets | **MVP** form, **Phase 2** widget |
| Receipts | Photo attached | Photo read by AI | **Future** |
| Multiple currencies | Not stated | Yes | **Future** |
| Backup and export | Backup and restore, Excel file | Sync in all plans; CSV when free, Excel when paid | **MVP** backup, **Phase 2** CSV |
| Passcode | Yes | Not stated | **Phase 2** |
| Sharing with others | Not stated | Paid plans | Not planned |

### What to take from them

| Pattern worth using | Why |
|---|---|
| Transfers kept out of spending | Moving your own money is not an expense |
| Refunds not counted as spending | Otherwise returns distort category totals |
| Bookmarks or one-tap widgets | Speeds up the small payments that alerts will miss |
| Budgets per category | A total alone does not show what to change |

### Limitations and opportunities

- **Money Manager:** adverts in the free version and a 15-asset limit [Fact S35]. Its listing describes manual recording, which is the main thing this app avoids.
- **Spendee:** the automation you want is mostly behind the top plan [Fact S40]. Some recent reviews mention slow entry and long loading, which the developer says it is fixing [Fact S38].
- **Opportunity:** a smaller app that does one person's capture, correction and reporting well, works offline, and explains why each transaction exists.

Their layouts, branding and wording will not be copied.

---

## 5. Functional Requirements

### Functional requirements

| ID | Requirement | Priority | Roadmap |
|---|---|---|---|
| **Capture** | | | |
| FR-01 | Guided setup for notification access, alert sources and Samsung battery settings | MVP | 3 |
| FR-02 | Read new notifications from approved apps only | MVP | 3 |
| FR-03 | Check the sender before storing anything, and discard everything else without saving it | MVP | 3 |
| FR-04 | Extract amount, direction, date and time, merchant, account, payment method and reference number | MVP | 3 |
| FR-05 | Give each result a confidence level and route it accordingly | MVP | 3 |
| FR-06 | Link alerts that describe the same payment | MVP | 3 |
| FR-07 | Review inbox for uncertain items | MVP | 3 |
| FR-08 | Capture health: last alert per source, hidden alerts, access status | MVP | 3 |
| FR-09 | Catch up on alerts still in the shade after a disconnection | MVP | 3 |
| FR-10 | Re-run improved parsing rules on unresolved alerts | MVP | 4 |
| FR-11 | Read past bank texts from the SMS inbox, only when you ask for it | MVP, moved from Future on 16 December 2026 | 3 |
| FR-12 | Import bank statement files | Future | Not scheduled |
| **Transactions** | | | |
| FR-13 | Add, edit and delete transactions, with undo | MVP | 2 |
| FR-14 | Four types: expense, income, transfer, refund | MVP | 2 |
| FR-15 | Accounts: bank, credit card, wallet, cash | MVP | 2 |
| FR-16 | Starter categories plus your own | MVP | 2 |
| FR-17 | Payment method on each transaction | MVP | 2 |
| FR-18 | Notes | MVP | 2 |
| FR-19 | Search and filter | MVP | 2 |
| FR-20 | Categorise by merchant, and learn from corrections | MVP | 4 |
| FR-21 | Link refunds and reversals to the original payment | MVP | 4 |
| FR-22 | Suggest transfers between your own accounts | MVP | 4 |
| FR-23 | Custom rules, such as "this text means this category" | Phase 2 | 6 |
| FR-24 | Quick-add home screen widget | Phase 2 | 6 |
| FR-25 | Split one payment across categories | Future | Not scheduled |
| FR-26 | Receipt photos | Future | Not scheduled |
| **Reports** | | | |
| FR-27 | Day, week and month totals: spending, income, net | MVP | 5 |
| FR-28 | Spending by category, highest first | MVP | 5 |
| FR-29 | Daily trend and comparison with the previous period | MVP | 5 |
| FR-30 | Home dashboard | MVP | 5 |
| FR-31 | Spending by merchant and by payment method | Phase 2 | 6 |
| FR-32 | Custom date ranges | Phase 2 | 6 |
| FR-33 | Monthly budgets, total and per category | Phase 2 | 6 |
| FR-34 | Detect recurring payments | Phase 2 | 6 |
| FR-35 | Weekly and monthly summary notification | Phase 2 | 6 |
| FR-36 | Spending forecast | Future | Not scheduled |
| **Data and security** | | | |
| FR-37 | Encrypted local database | MVP | 1 |
| FR-38 | Password-protected backup and restore | MVP | 2 |
| FR-39 | Delete all data | MVP | 2 |
| FR-40 | Delete original alert text after a set time | MVP | 3 |
| FR-41 | Export to CSV | Phase 2 | 6 |
| FR-42 | App lock with fingerprint or device PIN | Phase 2 | 6 |
| FR-43 | Cloud synchronisation | Future | 7 |
| **Currency** | | | |
| FR-44 | Hold foreign-currency payments until you enter the rupee amount | MVP | 3 |
| FR-45 | Automatic currency conversion | Future | Not scheduled |

### Non-functional requirements

Targets are proposals [Recommendation].

| ID | Requirement | Target |
|---|---|---|
| NFR-01 | Works offline | Every MVP feature works in aeroplane mode |
| NFR-02 | No network access | The final built app contains no internet permission |
| NFR-03 | Capture speed | Transaction visible within 2 seconds of the alert |
| NFR-04 | Report speed | Month report opens within 0.5 seconds with 20,000 transactions |
| NFR-05 | No data loss | Alert saved before its details are extracted, so a crash cannot lose it |
| NFR-06 | Exact money | No floating-point numbers for amounts anywhere |
| NFR-07 | Private logs | No amounts, names, account digits or alert text in logs |
| NFR-08 | Privacy of other messages | Personal messages and emails are never written to storage |
| NFR-09 | Safe upgrades | Every database upgrade is tested with data from every earlier version |
| NFR-10 | Readability | Text scales to 200%, and colour is never the only signal |
| NFR-11 | Battery | No polling and no permanent background task |

---

## 6. Notification-Based Transaction Detection

### What Android provides

| Topic | What is known | Effect on the design |
|---|---|---|
| Access | An app can read notifications through `NotificationListenerService`. You must switch this on yourself in system settings. The service is protected so that only the system can connect to it [Fact S4] | Setup screen with a direct link to the setting |
| Timing | The service must wait until the system says it is connected before doing anything [Fact S4] | Catch-up runs at that moment, not earlier |
| Threading | Since Android 7, its callbacks run on the app's main thread [Fact S4] | Hand work to a background thread at once |
| Current notifications | It can list notifications currently showing [Fact S4] | Recovers alerts not yet dismissed. Dismissed ones are lost |
| Filtering | Notification types such as ongoing or silent can be excluded [Fact S4] | Exclude ongoing ones, such as music. Keep silent ones, because bank alerts may be silent |
| Work profile | Listeners inside a work profile are ignored [Fact S4] | Install in the personal profile |
| One-time codes | Content is hidden from apps without special trust when a code is detected. This applies to every app regardless of its target version [Fact S5]. The exempting permission is limited to system-level apps and certain roles [Fact S7] | Detect it and tell you. A manual workaround exists, described below |
| Unknown apps | Apps installed from a file can be blocked from notification access until you choose "Allow restricted settings" [Fact S12, S13]. One developer reports that installs over USB are exempt, and that a Galaxy S23 Ultra on One UI 8.5 did not enforce the block even for a file install [Fact S14] | Install over USB. Setup explains the extra step if it appears |
| History | No access to past notifications was found in the documentation read | Capture begins on the day you switch it on |

**Notification access does not give access to bank accounts, balances or past transactions.** It sees only what another app chose to display, from the moment access is granted.

### If the capture test finds hidden bank alerts

Android System Intelligence, a system app, scans notifications and marks those containing codes as sensitive. Other listeners then receive only a placeholder, "Sensitive notification content hidden" [Fact S6]. No report was found of ordinary bank alerts being hidden this way.

**Emulator test, 15 December 2026.** Made-up bank texts were sent to Google Messages on an Android 17 emulator:

- A payment alert on its own was readable, even when it said "Never share your OTP".
- After a one-time code arrived, later payment alerts from the same sender were hidden too. Messages puts them in the same notification as the code.
- Alerts from another sender stayed readable.
- Once the notification was cleared, the next payment alert was readable again.

This matters because many banks send codes and payment alerts under the same sender name [Assumption]. Clearing a code's notification soon after using it should reduce the loss. Samsung's version of Android, or another messaging app, may behave differently.

A bank alert could also contain something that looks like a code, such as the number to contact if you did not make the payment [Assumption].

Two workarounds are reported for the phone's owner [Fact S6]. The first worked on the Android 17 emulator, but only after the app reconnected to notifications. The second has not been tested.

| Option | Effect | Cost |
|---|---|---|
| Grant this one app the exemption, using a developer command over USB | Only this app gains access to hidden content | The app could then also see real one-time codes, and the grant may need repeating after a full reinstall [Assumption]. It survived an app update on the emulator |
| Turn off "Enhanced notifications" in system settings | Nothing is marked sensitive | Removes the protection for every app with notification access, and turns off suggested replies |

**[Recommendation]** Use neither unless the test shows a real problem. If it does, prefer the first, and never store the text of one-time-code messages. The second weakens the whole phone and is not recommended.

### Your alert sources

The typical content below is an assumption until the capture test confirms it on your phone.

| Source | Typical content | Main weakness |
|---|---|---|
| **Bank SMS**, shown by your messaging app | Amount, direction, masked account, date, merchant or UPI ID, reference number | Optional for ₹500 or less from January 2027 [Fact S1] |
| **UPI apps** | Amount and person or shop | May not notify you of payments you make yourself. Mixes in offers and payment requests |
| **Bank emails**, shown by Gmail | Bank name, subject line, start of the message | The amount may be cut off. Arrives when Gmail syncs |

RBI's rule also says alerts should carry details such as account or card number, amount, date, time, channel and beneficiary [Fact S1]. That helps with SMS and email. It does not guarantee that the notification preview shows all of them.

**How the January 2027 change affects you**

| Payment | SMS | Email | Likely capture |
|---|---|---|---|
| Above ₹500 | Mandatory | Mandatory if the bank has your address | Good |
| ₹500 or less | Bank's choice | Mandatory if the bank has your address | Depends on Gmail previews |

HDFC has said it will stop SMS for UPI payments of ₹500 or less from 1 January 2027. ICICI will stop SMS for electronic transactions of ₹500 or less from 7 January. Canara will send SMS for debits above ₹200 [Fact S2, S3].

**Your banks and cards**

| Bank | Used for | SMS for ₹500 or less from January 2027 | SMS senders to allow |
|---|---|---|---|
| Kotak Mahindra Bank | UPI, RuPay credit card | Press reports say it will stop. They do not say which products are covered [Fact S49] | `KOTAKB`, `KOTAKD`, and `Kotak Mahindra Bank` for RCS messages [Fact S50] |
| HDFC Bank | UPI, debit card | Stops for UPI from 1 January. No statement found for debit cards [Fact S49] | `HDFCBK` [Fact S50] |
| Indian Overseas Bank | UPI | No statement found | `IOBCHN` [Fact S50] |

You pay with Paytm, Google Pay and Samsung Pay. Samsung Pay is part of the Samsung Wallet app. Whether each of them notifies you of payments you make is still a question for Roadmap 0.

- The Kotak Bank, HDFC Bank and IOB Connect apps are also on your phone. Their own alerts are tested as an extra source, because they may cover small payments that no longer get an SMS.
- Kotak uses more than one sender name. Allow each one when it appears, or some Kotak alerts will be dropped.
- A RuPay credit card payment made through UPI counts as spending on the card. Paying the card bill later is a transfer, as section 7 explains.
- The sender names and message styles come from an open-source expense tracker, not from the banks. The capture test will confirm them.

**Before testing:** confirm that each bank has your email address, and set Gmail to notify for all of these emails, not only important ones.

### Transaction extraction pipeline

```mermaid
flowchart TD
    A[Notification appears] --> B{App approved?}
    B -- No --> X[Discard, nothing stored]
    B -- Yes --> C{Sender approved?}
    C -- No --> X
    C -- Yes --> Z{One-time code?}
    Z -- Yes --> W[Record that one was ignored, not its text]
    Z -- No --> D[Save original alert, encrypted]
    D --> E{Content hidden by Android?}
    E -- Yes --> H[Count as hidden, suggest manual entry]
    E -- No --> F{Completed payment?}
    F -- No --> I[Ignore and record the reason]
    F -- Yes --> G[Extract details]
    G --> J[Assign confidence]
    J -- Low --> R[Review inbox, no transaction yet]
    J -- High or medium --> K{Same payment already known?}
    K -- Yes --> L[Link alert and fill missing details]
    K -- Unsure --> M[Hold for review, excluded from totals]
    K -- No --> N[Create transaction]
    N --> O{Confidence}
    O -- High --> P[Confirmed]
    O -- Medium --> Q[Needs review, counted in totals]
```

**Steps in words**

1. **Check the app.** Only packages you approved are considered.
2. **Check the sender.** Your messaging app and Gmail carry private messages too. If the sender is not an approved bank, the notification is dropped from memory and never saved.
3. **Separate bundled messages.** One notification may contain several messages, and an app may update a notification when a new message arrives. Each message is handled once. Android marks group summary notifications, which only say something like "3 new messages" [Fact S18]. These are skipped.
4. **Drop one-time codes, then save the original.** The text of a one-time-code message is never stored. Everything else is saved before it is interpreted, so a crash cannot lose it.
5. **Check for hidden content.** Android replaces the text with a placeholder. It is counted so you know something was missed.
6. **Decide whether a payment happened.** See the rejection list below.
7. **Extract details** using the matching rule for that bank or app.
8. **Assign confidence, then look for duplicates, then save.**

### Extracting each detail

| Detail | Approach | If missing |
|---|---|---|
| Amount | Number next to ₹, Rs or INR that is tied to a payment word. Never the balance or credit limit | Low confidence |
| Direction | Words such as debited, spent, paid, sent or credited, received, refunded | Low confidence |
| Date and time | From the text if present | Use the time Android says the alert was posted [Fact S17], and mark it as such |
| Merchant | Text after words such as "at", "to" or "Info", or the UPI ID | "Unknown merchant" |
| Account | Last digits of the account or card, matched to your accounts | "Unknown account" |
| Payment method | UPI, card, bank transfer (NEFT, IMPS, RTGS), ATM, wallet, based on keywords and source | "Unknown" |
| Reference number | UPI reference or transaction number | Duplicate check falls back to amount and time |

**Messages that must not become transactions**

| Type | Why it is tempting |
|---|---|
| One-time codes | Contain an amount, but the payment has not happened |
| Payment requests | "X has requested ₹500" |
| Failed or declined payments | Contain an amount and a merchant |
| Upcoming debits and bill reminders | "₹1,999 will be debited on…" |
| Offers and cashback promotions | Contain ₹ amounts |
| Balance and statement messages | Contain amounts that are not payments |

### Confidence levels

| Level | Conditions | What happens |
|---|---|---|
| **High** | Known bank or app rule matched, amount and direction are clear, and there is an account or reference number | Saved as Confirmed |
| **Medium** | Amount and direction are clear, but a general rule was used or the account and reference are missing | Saved as Needs review, and counted in totals |
| **Low** | Looks like a payment, but the amount or direction is unclear | Shown in the review inbox. No transaction until you act |
| **Ignored** | Matches the rejection list | Not shown. The reason is recorded for checking |

Plain conditions are recommended over a numeric score, because you can see exactly why an alert landed where it did and test each condition [Recommendation].

A missing merchant alone does not lower confidence. The transaction is still right for your totals and simply starts as uncategorised.

### Detecting duplicates

One UPI payment could produce an SMS, an app alert and an email. They must become one transaction with three linked alerts.

| Check, in order | Result |
|---|---|
| Same alert shown again or updated | Ignore the repeat |
| Same reference number, same direction, same amount | Same payment. Link |
| No differing reference numbers, and both texts give the same time to the second | Same payment. Link. A bank can send one card alert twice |
| Same reference number, opposite directions, both accounts yours | A transfer between your accounts. Suggest it |
| Both have reference numbers and they differ | Different payments. Keep both |
| A reference is missing on one side; same amount and direction; compatible accounts; close in time; **different** source types; exactly one match | Same payment. Link |
| As above, but with several possible matches | Hold for review |
| Same source type, same amount, close in time, no reference numbers | Probably two real payments. Keep both, count both, and mark them for review |
| Matches something you typed in on the same day | Hold, and ask "Is this the one you added?" |

"Close in time" compares the payment times given in the messages where available, because emails can arrive much later than SMS. A starting window of 10 minutes is proposed. Roadmap 0 will show whether that is right [Recommendation].

Held items are left out of totals, so an uncertain duplicate never counts twice.

### Keeping it extensible

- Each bank or app format is a separate, small rule with its own examples. Adding one must not affect the others.
- Order: specific bank rule first, then a general rule that can reach medium confidence at most.
- Each alert records which rule and version read it, so improved rules can be re-run on unresolved alerts.
- Every alert that was misread becomes a permanent test example, with personal details replaced.
- Rules ship inside the app. You are both user and developer, so a rule editor is not worth building.

### Reliability and background behaviour

| Risk | Response |
|---|---|
| Samsung puts the app to sleep [Fact S10, S11] | Setup opens the "Never sleeping apps" list, and the health screen reminds you after updates |
| The system disconnects the listener | Ask to be reconnected, then catch up from the shade |
| You force-stop the app or revoke access | Show a clear warning when the app next opens |
| A source goes silent | Health screen shows the last alert from each source |
| Alert dismissed while disconnected | Lost. Only manual entry can recover it |
| Phone restarted and not yet unlocked | Alerts in that period may be missed [Assumption] |
| SMS conversation already open on screen | The messaging app may not notify at all [Assumption] |

The system connects to the listener and wakes it when alerts arrive, so no permanent background task is needed [Recommendation].

### Why not read SMS directly?

| | Notification access | SMS permission |
|---|---|---|
| Sees SMS | Yes, when shown | Yes, including history |
| Sees UPI apps and email | Yes | No |
| One-time-code limits | Content hidden | Messages containing codes are delayed by three hours for most apps [Fact S8, S9] |
| Solves the ₹500 gap | Through email | No, because the SMS is never sent |

Google Play also restricts SMS access, with a budgeting exception that needs approval [Fact S44]. That matters only if you ever publish the app.

**[Recommendation]** Start with notifications only. Add SMS reading later (FR-11) only if the capture test shows that bank SMS are being hidden or missed.

**Changed on 16 December 2026.** You asked for earlier payments to be found, so FR-11 is now in scope, as an import you start yourself:

- New payments still come from notifications. The app works fully without the SMS permission.
- Android asks for the permission only after you tap **Look for payments**. You choose how far back, and see a count before anything is saved.
- Senders are compared first. Only the text of approved bank senders is opened.
- One-time codes and offers in past messages are never stored.
- Running it twice adds nothing, and a text that was already read from its notification is recognised.
- It also recovers payments whose notification Android hid.

**Past emails are not possible for now.** Reading old Gmail messages needs internet access and a Google sign-in, which would end the no-internet promise. New emails are read from their notifications. Whether past emails are worth that is your decision.

---

## 7. Transaction Management

### Types and their effect

| Type | Example | Spending | Income |
|---|---|---|---|
| Expense | Groceries by UPI | Adds | No effect |
| Income | Salary | No effect | Adds |
| Transfer | Savings to another own account, ATM withdrawal, credit card bill | No effect | No effect |
| Refund | Returned order, reversed payment | Subtracts | No effect |

Three consequences are worth noting:

- **ATM withdrawals** are transfers from your bank to your Cash account. Cash then becomes spending when you record what you bought.
- **Credit card purchases** count when you buy. Paying the card bill is a transfer. Counting both would double your spending [Recommendation, Open Q4].
- **Loading a wallet** is a transfer. Spending from it is the expense.

### Status

```mermaid
stateDiagram-v2
    [*] --> Confirmed: High confidence or typed in
    [*] --> NeedsReview: Medium confidence
    [*] --> Held: Possible duplicate or foreign currency
    NeedsReview --> Confirmed: You confirm or edit
    Held --> Confirmed: You resolve it
    Held --> Merged: You say it is the same payment
    Confirmed --> Deleted: You delete it
    NeedsReview --> Deleted: You delete it
    Deleted --> Confirmed: Undo
    Merged --> [*]
```

| Status | Counted in reports? |
|---|---|
| Confirmed | Yes |
| Needs review | Yes, with a note showing how many and how much |
| Held | No |
| Deleted | No |

"Merged" is an action rather than a stored status. The alert is attached to the existing transaction and the held copy is removed.

**Card holds and pre-authorisations** are not modelled separately. If one later settles for a different amount, you edit it.

### Review and correction

1. Home shows "3 to review".
2. Each item shows what was understood next to the original alert text.
3. You choose Confirm, Edit, Same as another, or Not a payment.
4. "Not a payment" keeps the alert marked as ignored, so it does not return.
5. When you change a category, the app asks whether to use it for this merchant from now on.
6. Your edits always win. A later alert can fill empty details but never replaces something you changed.

### Requirements by topic

| Topic | Rule |
|---|---|
| Manual entry | Only the amount is required. Type defaults to expense, date to now, account to the last one used |
| Editing | Every detail can be changed. Linked alerts stay attached |
| Deleting | Undo is offered. Deleted items are kept hidden, so the same alert cannot recreate them |
| Merchants | "SWIGGY*ORDER" and "swiggy@upi" can both belong to Swiggy. You can rename and combine merchants |
| Payments to people | The person is stored as the merchant. The category starts as uncategorised, because the purpose is unknown |
| Categories | Your choice first, then your rules (Phase 2), then the merchant's usual category, then a small built-in list, then Uncategorised |
| Removing a category | Hidden rather than deleted if transactions use it |
| Refunds | Matched by reference number, or suggested by merchant and amount. Linking is optional |
| Reversals | Treated as a refund of the full amount |
| Own transfers | Suggested when money leaves one of your accounts and arrives in another. You confirm |
| Search | By merchant, note or amount, with filters for date, type, category, account, method and status |

---

## 8. Expense Reports and Analytics

### Essential and advanced

| Report | Priority |
|---|---|
| Total spending, total income and net for a day, week or month | MVP |
| Spending by category, highest first | MVP |
| Daily spending trend | MVP |
| Comparison with the previous day, week or month | MVP |
| Spending by merchant | Phase 2 |
| Spending by payment method | Phase 2 |
| Custom date range | Phase 2 |
| Budget against actual | Phase 2 |
| Recurring payments | Phase 2 |
| Forecast | Future |

### Calculation rules

| Measure | Rule |
|---|---|
| Spending | Expenses minus refunds |
| Income | Income only. Refunds are not income |
| Net cash flow | Income minus spending. With card purchases counted on purchase, this will not match the change in your bank balance |
| Category total | Expenses minus refunds in that category. It can be negative if a refund lands in a quiet month |
| Average per day | Spending divided by days elapsed so far, not by the full period |
| Transfers | Excluded everywhere |
| Held and deleted items | Excluded everywhere |

**Worked example**

| Entry | Amount | Type | Spending | Income |
|---|---|---|---|---|
| Salary | ₹50,000 | Income | | +50,000 |
| Groceries | ₹1,200 | Expense | +1,200 | |
| Lunch | ₹300 | Expense | +300 | |
| Grocery refund | ₹200 | Refund | −200 | |
| To own savings | ₹5,000 | Transfer | | |
| ATM withdrawal | ₹2,000 | Transfer | | |
| Credit card bill | ₹8,000 | Transfer | | |
| **Total** | | | **₹1,300** | **₹50,000** |

Net cash flow is ₹48,700.

### Dates and boundaries

- A day runs from midnight to midnight, local time. The start belongs to the period and the end does not, so nothing is counted twice.
- Each transaction stores its local calendar date when recorded. Travelling to another time zone later does not move old transactions between days.
- The first day of the week is `[MISSING: week start day]` [Open Q2].
- The first day of the month is `[MISSING: month start day]`, either the 1st or your salary day [Open Q3].
- **Comparing unfinished periods:** 1 to 15 December is compared with 1 to 15 November, not all of November. If the earlier month is shorter, the comparison stops at its last day.
- **If the earlier period was zero,** the app shows the amount rather than a percentage.

### Refunds

A refund counts in the period when it arrives, in the category of the original payment. Past reports therefore never change after you have read them [Recommendation].

### Currency

- Reports are in rupees only.
- A payment in another currency is held with its original amount until you enter the rupee value from your statement.
- Reports say when a foreign payment is waiting, so the gap is visible.

### Incomplete data

| Situation | Treatment |
|---|---|
| Unknown merchant or category | Counted, under "Uncategorised" |
| Unknown account | Counted, under "Unknown account" |
| Time taken from the alert, not the text | Counted on the day the alert arrived, and marked |
| Items needing review | Counted, with a note such as "Includes 3 unreviewed, ₹1,240" |
| Capture was off for part of the period | The report shows the dates when alerts may be missing |

### Phase 2 analytics rules

- **Budgets:** monthly, either in total or per category. Spending follows the rules above. The progress bar shows the amount used, and text states the amount left.
- **Recurring payments:** at least three payments to one merchant, at similar intervals and similar amounts. They are shown as suggestions that you confirm or dismiss.

---

## 9. UI/UX and Application Navigation

### Structure

Three main tabs, with everything else one step away. Day, week and month are one Reports screen with a switch, not three screens. Adding and editing share one form.

```mermaid
flowchart LR
    S[Setup] --> H[Home]
    H --- T[Transactions]
    H --- P[Reports]
    H --> V[Review inbox]
    H --> E[Add or edit]
    T --> D[Transaction details]
    V --> D
    P --> T
    D --> E
    H --> G[Settings]
    G --> C[Categories and accounts]
    G --> A[Alert sources and health]
    G --> B[Backup and data]
    P -. Phase 2 .-> U[Budgets]
```

### Screens

| Screen | Priority | Purpose | Shows | Main actions | Leads to |
|---|---|---|---|---|---|
| **Setup** | MVP | Get capture working | What is read and what is never stored, with progress through each step | Grant access, choose sources, set Samsung battery option, skip | Home |
| **Home** | MVP | Today at a glance | Spent today, this week and this month; items to review; recent transactions; a warning if capture has stopped | Add, open review | Review, Details, Add, Settings |
| **Transactions** | MVP | Find anything | List grouped by day, with daily totals | Search, filter, add | Details |
| **Transaction details** | MVP | See and trust one record | All details, linked alerts, why it was captured | Edit, delete, link a refund, mark as transfer | Add or edit |
| **Add or edit** | MVP | Enter or correct | Amount first, then category, account, date and note | Save, cancel | Back to where you were |
| **Review inbox** | MVP | Clear uncertain items | What was understood beside the original text | Confirm, edit, same as another, not a payment | Details |
| **Reports** | MVP | Understand spending | Totals, comparison, daily chart, categories | Switch day, week or month; move between periods; tap a category | Transactions, filtered |
| **Categories and accounts** | MVP | Organise | Names, icons, colours, masked digits | Add, rename, hide | Settings |
| **Alert sources and health** | MVP | Keep capture reliable | Each source with its last alert, hidden count and access status | Turn on or off, approve a sender, fix access | System settings |
| **Backup and data** | MVP | Protect or erase data | Last backup date | Back up, restore, delete everything | System file picker |
| **Settings** | MVP | Entry point to the above | Links, week and month start, text retention | Open a section | As listed |
| **Budgets** | Phase 2 | Plan spending | Used and left per budget | Add, edit, remove | Reports |

### Loading, empty and error states

| Screen | Loading | Empty | Error |
|---|---|---|---|
| Setup | Not needed | Not applicable | "Access is still off", with steps for "Allow restricted settings" |
| Home | Totals appear as placeholders | "No spending yet. Add one, or wait for your next payment alert." | Banner: "Payment alerts stopped on 3 Jan. Fix this." |
| Transactions | Placeholder rows | "Nothing matches these filters", with Clear filters | Message with Try again |
| Details | Brief placeholder | "Original alert text was deleted on 3 Mar" | "This transaction no longer exists" |
| Add or edit | Not needed | Not applicable | Message beside the field, such as "Enter an amount above zero" |
| Review inbox | Placeholder rows | "All caught up" | Item stays in the list if saving fails |
| Reports | Placeholder chart | "No spending this week" | Message with Try again |
| Categories and accounts | Placeholder rows | Starter categories are always present | "This name is already used" |
| Alert sources and health | Placeholder rows | "No sources chosen yet" | "Notification access is off", with a link |
| Backup and data | Progress with percentage | "No backup yet" | "Wrong password or damaged file. Nothing was changed." |
| Budgets | Placeholder rows | "No budgets yet" | Message beside the field |

### Layout sketches

```text
 HOME                                    REPORTS
+-------------------------------+       +-------------------------------+
| Read Money                [=] |       |  [ Day ]  [ Week ]  [*Month*] |
|                               |       |  <      1-15 Dec 2026       > |
| Spent today                   |       |                               |
| Rs 640                        |       |  Spent            Rs 18,240   |
| This week       Rs 4,120      |       |  Rs 1,300 less than 1-15 Nov  |
| This month     Rs 18,240      |       |  Income           Rs 50,000   |
|                               |       |                               |
| [ 3 payments to review    > ] |       |  Daily spending               |
|                               |       |   _ ## _ # _ ### # _ ## _ #   |
| Recent                        |       |                               |
| Swiggy     Food      Rs 320   |       |  Groceries   #######  Rs 6,100|
| Metro      Travel    Rs  40   |       |  Food        #####    Rs 4,300|
| Priya      To review Rs 280   |       |  Travel      ###      Rs 2,450|
|                         ( + ) |       |  3 unreviewed, Rs 1,240       |
|  Home | Transactions | Reports|       |  Home | Transactions | Reports|
+-------------------------------+       +-------------------------------+
```

Figures are made up for illustration.

### Key flows

**Add a small payment by hand**

1. Tap + on any main tab.
2. Type the amount. The keypad is already open.
3. Tap a category from the most used ones.
4. Tap Save.

**First-time setup**

1. Read a short explanation of what the app reads and what it ignores.
2. Open the system setting and switch on notification access.
3. If Android blocks this, follow the "Allow restricted settings" steps.
4. Choose your messaging app, UPI apps and Gmail.
5. Approve bank senders as they appear. Only sender names are shown at this point, and no message text is stored.
6. Add the app to Samsung's "Never sleeping apps".
7. Make a small payment to check that capture works.

### Reusable Compose components

| Component | Used in |
|---|---|
| Amount text, with ₹ and Indian digit grouping (₹1,24,500) | Everywhere |
| Transaction row | Home, Transactions, Review |
| Category label with icon | Rows, forms, reports |
| Status badge (Needs review, Held) | Rows, details |
| Period switcher | Reports, Budgets |
| Summary card | Home, Reports |
| Bar chart | Reports, Budgets |
| Screen state holder for loading, empty and error | Every list and report |
| Confirmation dialog | Delete, restore, erase |

Simple bars can be drawn directly in Compose, so no chart library is needed [Recommendation].

Apps targeting Android 16 or later always draw behind the system bars, so every screen must leave room for them. The back gesture preview is also on by default [Fact S47].

---

## 10. Technical Architecture

### Current project

The folder contains an unmodified Android Studio starter project [Project]:

- Kotlin 2.2.10, Android Gradle Plugin 9.5.3 and a Compose release from February 2026
- Supports Android 10 and later, and targets Android 17
- One module, one screen, no database, no dependency injection

Two settings must change **before any real data is stored**:

| Setting | Now | Needed | Why |
|---|---|---|---|
| Cloud backup | On, with no exclusions | Off for both cloud backup and device transfer | Android would otherwise include the database in Google backups. Google advises turning backup off for sensitive apps [Fact S26] |
| App ID | `com.android.readmoney` | An ID of your own | `com.android` is Android's own naming space. Changing the ID later creates a separate app, so data would have to be moved [Open Q6] |

### Evaluation of the proposed stack

| Technology | Proposed role | Assessment | Verdict |
|---|---|---|---|
| **Kotlin** | Language | Already set up. Required for Room 3's generated code [Fact S22] | Keep |
| **Jetpack Compose** | Screens | Already set up, and suited to a small app with one developer | Keep |
| **Room** | Local database | Fits well. Should be the single source of truth | Keep, using Room 3 |
| **Encrypted SharedPreferences** | Secure settings | Every API in its library is deprecated in favour of platform features and direct use of Android Keystore [Fact S19, S20] | Replace |
| **Firestore** | Cloud database | Not needed for one phone. The better of the two Firebase databases if sync is ever added | Leave out until Roadmap 7 |
| **Realtime Database** | Cloud database | Duplicates Firestore. Its strengths, such as live presence, are irrelevant here | Remove |
| **Ktor** | Networking | Nothing to connect to. Firebase has its own networking | Remove |
| **Coil** | Image loading | The MVP shows only built-in icons | Leave out until receipt photos |
| **MVI and MVVM** | Screen architecture | Two names for parts of one approach here, not two layers | Combine, as below |

### Answers to your architecture questions

| Question | Answer | Reason |
|---|---|---|
| Are both Firebase databases needed? | No | Google recommends that new customers start with Firestore. Using both is possible but is not presented as the default [Fact S33] |
| Is Firebase needed at all? | No | One user on one phone has nothing to synchronise |
| Should Room be the main source of truth? | Yes | Google's guidance is that the local database should be the only source the screens read from in an offline-first app [Fact S28] |
| Should cloud sync be optional? | Yes | Your decision is phone only. The design leaves room to add it |
| Is Ktor needed? | No | There are no web services to call |

### Replacing Encrypted SharedPreferences

There are two separate needs, and they call for different tools [Recommendation]:

- **Ordinary settings**, such as the week start day, go in Jetpack DataStore. They are not sensitive.
- **The database key** is random, encrypted by a key in Android Keystore, and only its encrypted form is stored. Keystore keys cannot be extracted and never enter the app's own process [Fact S25].

DataStore 1.3.0 also offers an add-on for encrypting stored settings [Fact S21]. The MVP does not need it.

### Room 3 or Room 2

| | Room 3 | Room 2 |
|---|---|---|
| Stable version | 3.0.3, September 2026 [Fact S22] | 2.8.5, September 2026 [Fact S48] |
| Works with SQLCipher | Yes [Fact S23] | Yes [Fact S23] |
| Changing later | Nothing to change | Moving to Room 3 means new package names throughout [Fact S22] |

**[Recommendation]** Use Room 3, because this is a new project with nothing to migrate. Roadmap 1 begins by proving that Room 3 and SQLCipher work together on your phone. If they do not, use Room 2.8.

### Recommended structure

```mermaid
flowchart TB
    subgraph OUT[Other apps on the phone]
        SMS[Messaging app]
        UPI[UPI apps]
        MAIL[Gmail]
    end
    subgraph APP[Read Money, one module, no internet permission]
        LIS[Notification listener]
        subgraph LOGIC[Plain Kotlin logic]
            PIPE[Alert pipeline]
            PARSE[Parsing rules]
            DUP[Duplicate matching]
            CALC[Report rules]
        end
        subgraph DATA[Data layer]
            REPO[Repositories]
            DB[(Room and SQLCipher)]
            SET[(DataStore settings)]
            BAK[Encrypted backup]
        end
        subgraph UI[UI layer]
            VM[One ViewModel per screen]
            SCR[Compose screens]
        end
    end
    KEY[Android Keystore]
    FILE[Backup file you choose]
    SMS --> LIS
    UPI --> LIS
    MAIL --> LIS
    LIS --> PIPE
    PIPE --> PARSE
    PIPE --> DUP
    PIPE --> REPO
    REPO --> DB
    REPO --> SET
    REPO --> BAK
    BAK --> FILE
    KEY --> DB
    REPO --> VM
    CALC --> VM
    VM --> SCR
    SCR -- your actions --> VM
    VM --> REPO
```

| Part | Responsible for | Must not |
|---|---|---|
| Notification listener | Receiving notifications and passing on approved ones | Parse text or touch the database on the main thread |
| Plain Kotlin logic | Parsing, confidence, duplicates, report rules | Use any Android class, so it can be tested without a phone |
| Repositories | The only route to stored data | Contain screen logic |
| ViewModels | Turning data into one state per screen, and handling actions | Talk to the database directly |
| Compose screens | Display and input | Make decisions about money |

### MVI and MVVM together

Each screen has one ViewModel (the MVVM part). It exposes one state object, and receives your actions as a defined list of events (the MVI part). State flows to the screen and events flow back, which matches Google's recommended one-way data flow [Fact S27].

No MVI library, shared base class or separate "reducer" layer is needed at this size [Recommendation].

Google describes a separate domain layer as optional, to be used only when needed [Fact S27]. Here it is used only for the capture pipeline and report rules. Simple screens go straight from ViewModel to repository.

### Other technical concerns

| Concern | Recommendation | Reason |
|---|---|---|
| **Modules** | One module with clear packages | One developer and about a dozen screens. Splitting adds build files with no benefit yet |
| **Dependency injection** | Pass dependencies through constructors, created in one central place | Only a handful of shared objects exist. Adopt Hilt if that stops being true |
| **Background work** | None scheduled in the MVP. Old alert text is cleared when the app opens or the listener connects | Samsung restricts scheduled jobs for sleeping apps anyway [Fact S10] |
| **Later background work** | WorkManager for summaries (Phase 2) and sync (Future) | Its tasks are deferred while the phone is idle [Fact S46], which is acceptable for both |
| **Expected failures** | Return a named result, such as "hidden", "unclear amount" or "duplicate" | These are normal outcomes, not crashes |
| **Unexpected failures** | Keep the saved alert, mark it failed, and allow a retry | One bad alert must not stop the rest |
| **Logging** | Local counters only: received, saved, ignored, hidden, failed | Useful for diagnosis without exposing financial data |
| **Crash reporting** | None sent anywhere. Read Android's own record of why the app last stopped | Online services need internet access |
| **Memory** | Load the transaction list in pages | Android 17 can stop apps that use unusually large amounts of memory [Fact S8] |

### Testing

| Area | Method |
|---|---|
| Parsing rules | A growing set of real alerts with personal details replaced, each with its expected result |
| Rejection list | Codes, requests, offers and failed payments that must never become transactions |
| Duplicates | Every row of the table in section 6, in every arrival order |
| Report rules | The worked example in section 8, plus month ends, leap years and unfinished periods |
| Database | Queries against a temporary database, and upgrades from every earlier version |
| Backup | Back up, erase, restore and compare. Also a wrong password and a damaged file |
| Screens | The main flows in section 9 |
| Real device | Phone locked, restarted, offline, on battery saver and unused for several days |

---

## 11. Database and Data Model

### Which proposed entities are needed

| Proposed entity | Decision | Reason |
|---|---|---|
| Transaction | Table, MVP | Core record |
| Category | Table, MVP | You can add your own |
| Account | Table, MVP | Needed for transfers and matching |
| Merchant | Table, MVP | Holds the usual category |
| NotificationSource | Table, MVP | Approved apps and senders |
| Budget | Table, Phase 2 | Not used before then |
| TransactionRule | Table, Phase 2 | The merchant's usual category covers the MVP |
| PaymentMethod | Fixed list, not a table | The choices are few and do not change |
| MonthlyReport | Calculated, not stored | A stored copy can disagree with the transactions after an edit |
| UserSettings | DataStore, not a table | A handful of single values |
| **CapturedAlert** (added) | Table, MVP | Needed for review, duplicates and re-running rules |
| **MerchantAlias** (added) | Table, MVP | Several spellings belong to one merchant |

### Relationships

```mermaid
erDiagram
    ACCOUNT ||--o{ TRANSACTION : "paid from or into"
    CATEGORY ||--o{ TRANSACTION : "classifies"
    MERCHANT ||--o{ TRANSACTION : "paid to"
    CATEGORY ||--o{ MERCHANT : "usual category"
    MERCHANT ||--o{ MERCHANT_ALIAS : "also known as"
    TRANSACTION ||--o{ CAPTURED_ALERT : "supported by"
    NOTIFICATION_SOURCE ||--o{ CAPTURED_ALERT : "sent"
    ACCOUNT ||--o{ NOTIFICATION_SOURCE : "default account"
    TRANSACTION ||--o{ TRANSACTION : "refunded by"
    CATEGORY ||--o{ BUDGET : "limited by, Phase 2"
    CATEGORY ||--o{ TRANSACTION_RULE : "assigned by, Phase 2"
```

### Entities

Every table's primary key is `id`, a randomly generated unique text value, except MerchantAlias. Random IDs do not clash in practice, so records keep the same identity through backup, restore and any later sync [Recommendation].

#### Transaction (MVP)

One payment, receipt, transfer or refund.

| Field | Required | Notes |
|---|---|---|
| id | Yes | Primary key |
| type | Yes | Expense, Income, Transfer, Refund |
| amountMinor | Yes | Whole paise, always above zero. The type gives the direction |
| currencyCode | Yes | INR for anything counted in reports |
| originalAmountMinor, originalCurrencyCode | No | Kept when a foreign payment is converted |
| occurredAt | Yes | Exact moment |
| localDate | Yes | Calendar day used by reports |
| timeSource | Yes | From text, from alert time, or typed in |
| accountId | No | Empty means unknown account |
| counterAccountId | No | The other account in a transfer |
| categoryId | Yes, except transfers | Uncategorised by default |
| merchantId | No | Empty means unknown merchant |
| rawDescription | No | Merchant text exactly as received |
| paymentMethod | Yes | UPI, card, bank transfer, ATM, wallet, cash, other or unknown |
| referenceNumber | No | For duplicate checks |
| status | Yes | Confirmed, Needs review, Held |
| reviewReason | No | For example, possible duplicate or foreign currency |
| origin | Yes | Captured or typed in |
| relatedTransactionId | No | The original payment, for a refund |
| possibleDuplicateOfId | No | The suspected match, for a held item |
| note | No | Free text |
| userEditedAt | No | Set when you edit, and protects your changes |
| createdAt, updatedAt | Yes | |
| deletedAt | No | Set when deleted, so undo works and the alert cannot recreate it |

#### CapturedAlert (MVP)

One message received from an approved sender.

| Field | Required | Notes |
|---|---|---|
| id | Yes | Primary key |
| sourceId | Yes | Link to NotificationSource |
| fingerprint | Yes | Built from source, sender, text and message time. Unique |
| notificationKey | Yes | Android's own identifier, used to recognise updates |
| postedAt | Yes | |
| title, body | No | Original text, encrypted with the database and cleared after the retention period |
| outcome | Yes | New, Saved, Linked, Needs input, Ignored, Hidden, Failed |
| ignoreReason | No | For example, one-time code or offer |
| confidence | No | High, medium or low |
| parserId, parserVersion | No | Which rule read it |
| transactionId | No | Set when saved or linked |

One-time-code messages are the exception: their text is never stored, only the fact that one was ignored.

#### Account (MVP)

| Field | Required | Notes |
|---|---|---|
| id | Yes | Primary key |
| name | Yes | Unique |
| type | Yes | Bank, credit card, wallet, cash |
| maskedDigits | No | Last digits only. The full number is never stored |
| institution | No | Bank name |
| isArchived | Yes | Hidden from choices but kept in history |

Balances are not stored. Without complete data, a calculated balance would look exact and be wrong [Recommendation].

#### Category (MVP)

| Field | Required | Notes |
|---|---|---|
| id | Yes | Primary key |
| name, kind | Yes | Kind is expense or income. Unique together |
| icon, colour | Yes | From a built-in set |
| isSystem | Yes | Uncategorised cannot be removed |
| isArchived, sortOrder | Yes | |

#### Merchant and MerchantAlias (MVP)

| Entity | Field | Required | Notes |
|---|---|---|---|
| Merchant | id | Yes | Primary key |
| Merchant | displayName | Yes | |
| Merchant | defaultCategoryId | No | Learned from your corrections |
| MerchantAlias | aliasText | Yes | Primary key. The tidied form of text or UPI ID seen in alerts |
| MerchantAlias | merchantId | Yes | Link to Merchant |

#### NotificationSource (MVP)

**As built:** two smaller tables. `alert_app` holds each app with its switch and last alert. `alert_sender` holds each sender name once per channel, as allowed, waiting or refused, because the same bank sender can show up in more than one messaging app. The account comes from the alert's last digits, or from the bank when it has only one account of that kind, so no default account is stored. `captured_alert` also keeps the message's number in the SMS inbox and a fingerprint of its text, so a notification and the same text in the inbox are recognised as one. No fingerprint is kept for one-time codes.


| Field | Required | Notes |
|---|---|---|
| id | Yes | Primary key |
| packageName | Yes | The app that shows the alert |
| senderPattern | Yes | The approved sender. Blank means any sender, which is allowed only for UPI and bank apps |
| displayName | Yes | For example, "HDFC Bank SMS" |
| channel | Yes | SMS, UPI app, email or bank app |
| isEnabled | Yes | |
| defaultAccountId | No | Used when the alert names no account |
| lastAlertAt | No | For the health screen |

#### Budget and TransactionRule (Phase 2)

| Entity | Field | Required | Notes |
|---|---|---|---|
| Budget | id | Yes | Primary key |
| Budget | categoryId | No | Empty means the total budget |
| Budget | amountMinor | Yes | Monthly limit in paise |
| Budget | effectiveFrom | Yes | A change starts a new row, so past months keep their old limit |
| TransactionRule | id | Yes | Primary key |
| TransactionRule | matchField, matchText | Yes | What to look for, and where |
| TransactionRule | minAmountMinor, maxAmountMinor | No | Limits the rule to a range |
| TransactionRule | setCategoryId, setType | At least one | What to apply |
| TransactionRule | priority, isEnabled | Yes | The lowest priority number wins |

### Links between tables

| Link | When the parent is removed |
|---|---|
| Transaction to Account, Category or Merchant | Blocked. Accounts and categories are archived instead, and merchants are combined |
| Transaction to its original payment or suspected duplicate | Link cleared, transaction kept |
| CapturedAlert to Transaction | Link cleared, alert kept |
| CapturedAlert to NotificationSource | Blocked. The source is switched off instead |
| NotificationSource to Account | Link cleared |
| Merchant to Category | Link cleared |
| MerchantAlias to Merchant | Removed with it |
| Budget and TransactionRule to Category | Blocked. The category is archived instead |

### Indexes

| Table | Index on | Serves |
|---|---|---|
| Transaction | localDate | Every report, and the main list |
| Transaction | categoryId, localDate | Category totals and drill-down |
| Transaction | accountId, localDate | Filters and transfer matching |
| Transaction | merchantId, localDate | Merchant reports and refunds |
| Transaction | referenceNumber | Duplicate check. Not unique, because both sides of a transfer can share one |
| Transaction | amountMinor, occurredAt | Duplicate check without a reference |
| Transaction | status | Review inbox |
| Transaction | relatedTransactionId | Refund links |
| CapturedAlert | fingerprint, unique | Blocks repeats |
| CapturedAlert | outcome | Unresolved alerts |
| CapturedAlert | transactionId | Details screen |
| CapturedAlert | sourceId, postedAt | Health screen and clearing old text |
| NotificationSource | packageName, senderPattern, unique | Filtering |

### Protecting against duplicates

Three layers work together:

1. The unique fingerprint stops the same alert being saved twice.
2. The matching table in section 6 links different alerts for one payment.
3. Saving a transaction and linking its alert happen as one step, and alerts are processed one at a time. Two alerts arriving together therefore cannot both create a transaction.

### Money

- Amounts are whole numbers of paise. ₹1,250.50 is stored as 125050.
- Decimal fractions such as 0.1 cannot be stored exactly in ordinary floating-point numbers, so those are never used.
- The currency code is always stored beside the amount. Some currencies have no smaller unit, so the number of decimal places depends on the currency.

### Upgrading the database

- Export the database layout for every version and keep it in version control. Room's automatic upgrades depend on it [Fact S43].
- Use automatic upgrades for simple additions, and written ones for anything that moves data.
- Never enable the option that erases data when an upgrade is missing [Fact S43].
- Test upgrades from every earlier version, not only the last one.
- Make a backup before installing a version that changes the database.

---

## 12. Security and Privacy

### What the app can and cannot see

Notification access is broad. Android shows the app nearly every notification, including private chats. The protections are therefore rules inside the app, backed by the fact that it cannot connect to the internet:

- Anything not from an approved app and sender is dropped from memory and never saved.
- With no internet permission, the app itself cannot upload anything.
- The one way data leaves is a backup or export file that you create.

### Risks and mitigation

| Risk | Severity | Mitigation |
|---|---|---|
| Private messages stored by accident | High | Sender check before saving, and tests that confirm nothing else is written |
| Phone lost or stolen | High | Phone lock, encrypted database, and app lock in Phase 2 |
| Database copied off the phone | High | SQLCipher encryption, with the key protected by Keystore |
| Database key lost, for example after a Keystore failure | High | Data cannot be read without it. Backups use your password instead, so they still work |
| Data sent to Google by automatic backup | High | Turn off cloud backup and device transfer |
| Backup file falls into the wrong hands | Medium | Encrypted with a key made from your password |
| Backup password forgotten | Medium | Cannot be recovered. The app says so clearly when you set it |
| Financial details in logs | Medium | Nothing sensitive logged, and checked by a test |
| A library quietly adds internet access | Medium | Check the permissions of every finished build |
| Screen contents captured or shown in recent apps | Medium | Block screenshots on financial screens in the installed release version |
| The exemption for hidden alerts is granted | Medium | Optional and off by default. The text of one-time-code messages is never stored |
| Fake bank message creates a false transaction | Low | It affects only your records. Sender approval and review catch most. Links in alerts are never opened |

### Controls

| Topic | Approach |
|---|---|
| **Encryption at rest** | Whole database encrypted with SQLCipher, on top of Android's own storage encryption |
| **Database key** | Random, and encrypted by a Keystore key. The Keystore key must not require a fingerprint or an unlocked screen, because alerts arrive while the phone is locked [Recommendation] |
| **App lock (Phase 2)** | Guards the screens only. Capture continues in the background |
| **Preferences** | Nothing sensitive is stored there except the encrypted database key |
| **Original alert text** | Cleared after a set period, with 90 days recommended [Open Q5]. The transaction stays |
| **Backup** | Encrypted and tamper-evident, with the key derived slowly from your password to resist guessing. Versioned so older backups still open. Original alert text is left out |
| **Restore** | The whole file is checked before anything is replaced. If it fails, current data is untouched |
| **Export (Phase 2)** | CSV is not encrypted. The app warns you before saving |
| **Delete all** | Removes the database, keys, settings and temporary files. Files you saved elsewhere must be deleted by you |
| **Authentication** | None in the MVP, because there is no account or server |

SQLCipher's free edition has a BSD-style licence that requires a notice in the app or its documentation [Fact S24]. An entry in Settings covers this.

### Permissions

| Permission | Needed | Priority |
|---|---|---|
| Notification access | Yes, granted by you in system settings | MVP |
| Storage | No. Android's file picker gives access only to the file you choose | Not planned |
| Internet | No, unless sync is added | Future |
| SMS (read only) | Optional. Asked for only when you look for past payments | MVP |
| Show notifications | For weekly and monthly summaries | Phase 2 |
| Biometrics | For app lock | Phase 2 |

### If cloud sync is ever added

Firebase security rules and sign-in become essential. Only your own signed-in account may read or write your records, and everything else is denied by default. Records should be encrypted on the phone before upload, so that Google stores only unreadable data. Adding the internet permission also ends the app's strongest privacy guarantee, so this deserves a deliberate decision.

---

## 13. Cost and Infrastructure Analysis

### Recommended setup

**Recurring cost: none.** The MVP uses no server, account or metered service, and all MVP features work offline. What remains is your time, mainly adding rules when banks change their wording.

### Installing on your own phone

Google is introducing developer verification for Android apps. Protections were due to begin on 30 September 2026 in Brazil, Indonesia, Singapore and Thailand, with worldwide expansion planned for 2027 [Fact S15].

| Route | Verification | Cost |
|---|---|---|
| Android Studio over USB | Not required. Installs made through Android's developer connection (ADB) are exempt [Fact S15] | None |
| Limited distribution account | Google account and payments profile, no government ID, up to 50 devices [Fact S16] | Free |
| Full distribution account | Identity check [Fact S15] | $25 [Fact S15] |

**[Recommendation]** Install from Android Studio. Samsung's Auto Blocker stops apps from unauthorised sources and commands over USB [Fact S45], so it may need to be switched off while installing.

Always sign with the same key and keep a copy of it. Android accepts an update only if the signature matches. Otherwise you would have to uninstall, which deletes the data.

### Firebase, if sync were added later

Current free allowances, which may change:

| Service | Free allowance | Source |
|---|---|---|
| Firestore | 1 GiB stored, 50,000 reads, 20,000 writes and 20,000 deletes a day, 10 GiB transfer a month. One free database per project | S29, S31 |
| Realtime Database | 1 GB stored, 360 MB download a day, 100 connections at once | S29 |
| Authentication | 50,000 monthly active users. Phone sign-in is charged per SMS | S29 |
| Cloud Storage | Requires the pay-as-you-go plan, although free usage exists within it | S34 |

**Estimated use:** 30 transactions a day with 3 writes each is 90 writes, or about 0.5% of the daily allowance. At about 1 KB each, a year of records is about 11 MB, or about 1% of the storage allowance [Assumption].

**What happens at the limit:** Google's plan page says a product is shut off for the rest of the month on the free plan [Fact S30]. Firestore's own documentation describes a daily reset instead [Fact S32]. On the pay-as-you-go plan, extra use is billed, and budget alerts do not cap charges [Fact S30].

### Comparison of options

| Option | Recurring cost | Complexity | Works offline | Data leaves the phone |
|---|---|---|---|---|
| **Phone only, with encrypted backup file** (chosen) | None | Lowest | Yes | Only the file you save |
| Phone first, Firestore sync | None expected within current free limits | Medium: sign-in, rules, conflicts | Yes | Yes |
| Firestore and Realtime Database | None expected within current free limits | High, with no benefit | Yes | Yes |
| Own server | Hosting and upkeep | Highest | Depends on design | Yes |

Through Android's file picker, a backup file can be saved to Google Drive if that app offers itself as a location. The Drive app then does the upload, and the file is already encrypted [Assumption].

---

## 14. MVP Scope and Feature Prioritisation

### MVP

The MVP covers Roadmap 0 to 5.

| Area | Included | Requirements |
|---|---|---|
| Capture | SMS, UPI app and email notifications, confidence, duplicates, review, health, past bank texts | FR-01 to FR-11 |
| Transactions | Manual entry, types, accounts, categories, search, learning from corrections, refunds, transfers | FR-13 to FR-22 |
| Reports | Day, week, month, categories, trend, comparison, dashboard | FR-27 to FR-30 |
| Data | Encryption, backup, restore, erase, text retention | FR-37 to FR-40 |
| Currency | Hold foreign payments for your input | FR-44 |

### Phase 2

| Feature | Requirement |
|---|---|
| Custom rules | FR-23 |
| Quick-add widget | FR-24 |
| Merchant and payment-method reports | FR-31 |
| Custom date ranges | FR-32 |
| Budgets | FR-33 |
| Recurring payments | FR-34 |
| Summary notifications | FR-35 |
| CSV export | FR-41 |
| App lock | FR-42 |

### Future

| Feature | Build it only if |
|---|---|
| Statement import (FR-12) | Too many small payments are still missed |
| Split payments (FR-25) | You often need it |
| Receipt photos (FR-26) | You want proof of purchase. This is when Coil becomes useful |
| Forecast (FR-36) | Budgets prove useful |
| Cloud sync (FR-43) | You start using a second device |
| Currency conversion (FR-45) | You often pay in other currencies |

### Acceptance criteria for the MVP

| Capability | Accepted when |
|---|---|
| **Capture** | With the phone locked, a supported payment alert creates one transaction within 2 seconds |
| **Privacy** | A private chat message and a personal email arrive, and neither appears anywhere in the database or logs |
| **Accuracy** | Of 100 real auto-saved payments, at least 98 have the right amount and direction |
| **Rejection** | One-time codes, requests, offers and failed payments in the test set create no transactions |
| **Duplicates** | One payment reported by SMS, UPI app and email with the same reference number becomes one transaction, whatever order they arrive in |
| **Separate payments** | Two real payments of ₹20 to the same shop within 5 minutes both remain |
| **Hidden alerts** | A hidden alert raises the hidden count and suggests adding the payment by hand |
| **Correction** | Changing a merchant's category, and choosing to remember it, applies to its next payment |
| **Own edits** | A later alert for the same payment does not overwrite an edited category |
| **Transfers** | A transfer between own accounts changes neither spending nor income |
| **Refunds** | A refund reduces spending in the month it arrives |
| **Reports** | The worked example in section 8 gives ₹1,300 spending and ₹48,700 net |
| **Offline** | Every MVP feature works in aeroplane mode |
| **Backup** | After backup, erase and restore, every transaction, category and account matches the original |
| **Failed restore** | A wrong password or damaged file changes nothing |
| **No network** | The finished app lists no internet permission |

---

## 15. Phased Implementation Roadmap

### Changes to your proposed order

| Change | Reason |
|---|---|
| **Roadmap 0, a capture test, comes first** | The whole idea depends on what your phone really shows. This is the cheapest way to find out |
| **Encrypted backup moves from the last step to Roadmap 2** | With phone-only storage, a lost phone means lost data. Backup must exist before real records build up |
| **The last step becomes cloud sync only** | It is optional, and nothing else depends on it |

```mermaid
flowchart LR
    R0[0 Capture test] --> G{Good enough?}
    G -- Yes --> R1[1 Foundation]
    G -- Partly --> X[Adjust sources, then continue]
    X --> R1
    G -- No --> Y[Rethink capture or adopt another app]
    R1 --> R2[2 Manual transactions and backup]
    R2 --> R3[3 Detection]
    R3 --> R4[4 Categories and correction]
    R4 --> R5[5 Reports]
    R5 --> M((MVP))
    M --> R6[6 Budgets and analytics]
    R6 -.-> R7[7 Optional sync]
```

### Roadmap 0 – Capture test

| | |
|---|---|
| **Objective** | Learn what payment alerts your phone shows, and whether they can be read |
| **Features** | A throwaway app that records alerts from approved senders and shows them in a list |
| **Depends on** | Notification access, and bank emails switched on |
| **Deliverables** | Results table by source and amount, a set of anonymised sample alerts, and a decision to continue or change |
| **Accepted when** | It has run for at least two weeks covering 1 and 7 January 2027, and every payment has been checked against your bank statement |
| **Major risks** | Too few payments to judge. Alerts cut short or hidden. Samsung stopping the app |

The test app must already have cloud backup off and no internet permission, because it stores real alerts. Delete it and its data afterwards.

**Questions to answer**

1. What share of payments above ₹500, and of ₹500 or less, produced a readable alert?
2. Were any alerts hidden by Android?
3. Do Gmail previews include the amount?
4. Do your UPI apps notify you of payments you make?
5. How far apart do SMS, app and email alerts arrive?
6. Does capture survive a restart, and several days without opening the app?

**Proposed decision rule [Recommendation]**

| Result | Decision |
|---|---|
| At least 90% above ₹500, and at least 70% of smaller payments | Continue as planned |
| At least 90% above ₹500, but fewer than 70% of smaller ones | Continue, with more weight on quick entry and possibly statement import |
| Below 90% above ₹500 | Find the cause first. Consider SMS reading, or adopt an existing app |

### Roadmap 1 – Project foundation and local database

| | |
|---|---|
| **Objective** | A secure base to build on |
| **Features** | Final app ID, backup settings, navigation, theme, encrypted database (FR-37) |
| **Depends on** | Results of Roadmap 0, and the app ID decision |
| **Deliverables** | App that opens to empty screens, database version 1, automated tests running |
| **Accepted when** | The database cannot be opened without its key; data survives a restart; the finished app has no internet permission |
| **Major risks** | Room 3 and SQLCipher not working together. Prove this first, with Room 2.8 as the fallback |

### Roadmap 2 – Manual transaction management and backup

| | |
|---|---|
| **Objective** | A usable expense tracker before any automation |
| **Features** | FR-13 to FR-19, FR-38, FR-39 |
| **Depends on** | Roadmap 1 |
| **Deliverables** | Transactions, details, add and edit, categories and accounts, backup and restore |
| **Accepted when** | A typical expense takes 10 seconds or less to add; backup, erase and restore returns identical data |
| **Major risks** | Manual entry being too slow. Backup faults noticed only when needed |

### Roadmap 3 – Notification-based detection

| | |
|---|---|
| **Objective** | Payments record themselves |
| **Features** | FR-01 to FR-09, FR-11, FR-40, FR-44 |
| **Depends on** | Roadmap 2, and the samples from Roadmap 0 |
| **Deliverables** | Setup, alert pipeline, rules for your banks and apps, review inbox, health screen |
| **Accepted when** | The capture, privacy, accuracy, rejection, duplicate, separate-payment and hidden-alert criteria in section 14 pass |
| **Major risks** | Changing formats, wrong duplicate matches, Samsung stopping the app |

### Roadmap 4 – Automatic categorisation and correction

| | |
|---|---|
| **Objective** | Fewer corrections each week |
| **Features** | FR-10, FR-20, FR-21, FR-22 |
| **Depends on** | Roadmap 3 |
| **Deliverables** | Merchant learning, refund links, transfer suggestions, re-running of rules |
| **Accepted when** | The correction, own-edit, transfer and refund criteria in section 14 pass; at least 80% of payments to known merchants need no category change |
| **Major risks** | UPI IDs that do not identify a shop. Payments to people, which have no obvious category |

### Roadmap 5 – Daily, weekly and monthly reports

| | |
|---|---|
| **Objective** | Answer where the money went. Completes the MVP |
| **Features** | FR-27 to FR-30 |
| **Depends on** | Roadmap 2 for data, Roadmap 4 for useful categories, and the week and month start decisions |
| **Deliverables** | Reports screen, finished Home screen |
| **Accepted when** | Worked example matches exactly; totals match the transaction list for every period; a month opens within 0.5 seconds with 20,000 transactions |
| **Major risks** | Errors at date boundaries. Misleading comparisons for unfinished periods |

### Roadmap 6 – Budgeting and analytics

| | |
|---|---|
| **Objective** | Help change spending, not only observe it |
| **Features** | FR-23, FR-24, FR-31 to FR-35, FR-41, FR-42 |
| **Depends on** | MVP, with at least three months of data for monthly recurring payments |
| **Deliverables** | Budgets, extra reports, widget, export, app lock |
| **Accepted when** | Budget totals match report totals; a known monthly payment is suggested after its third occurrence |
| **Major risks** | Scope growth. Build items one at a time, in the order you miss them |

### Roadmap 7 – Optional cloud synchronisation

| | |
|---|---|
| **Objective** | Use more than one device, only if you need to |
| **Features** | FR-43 |
| **Depends on** | MVP, a Firebase project, and a decision to add internet access |
| **Deliverables** | Sign-in, security rules, encrypted sync, conflict handling |
| **Accepted when** | The app works fully when signed out; another account cannot read your data; edits on two devices end up the same on both |
| **Major risks** | Loss of the no-internet guarantee. Conflicting edits. Dependence on Google's limits and prices |

---

## 16. Technical Risks and Mitigation

Likelihood and impact are judgements [Assumption].

| # | Area | Risk | Likelihood | Impact | Mitigation |
|---|---|---|---|---|---|
| 1 | Detection | Small payments produce no SMS from January 2027 | High | High | Email alerts, quick entry, and statement import if needed |
| 2 | Platform | Android hides bank alerts as if they were codes | Unknown | High | Test first, count hidden alerts, and use the single-app exemption only if needed |
| 3 | Platform | Samsung stops the app in the background | Medium | High | "Never sleeping apps", and a health warning |
| 4 | Detection | Email previews leave out the amount | Medium | High | Test first. Otherwise ask you to add the amount |
| 5 | Detection | Banks change their wording | High | Medium | Unmatched alerts go to review. Rules are small and can be re-run |
| 6 | Integrity | One payment counted twice | Medium | High | Three layers of protection. Unsure matches are held out of totals |
| 7 | Integrity | Two real payments merged into one | Low | High | Different references never merge. Same-source pairs are kept separate |
| 8 | Integrity | Wrong amount saved, such as the balance | Low | High | Amount must be tied to a payment word. Every mistake becomes a test |
| 9 | Integrity | You assume records are complete when they are not | Medium | Medium | Reports show gaps. Compare with the bank statement each month |
| 10 | Privacy | Private messages saved | Low | High | Sender check before saving |
| 11 | Data loss | Phone lost, or database key lost | Low | High | Password-protected backup, with a reminder in the app |
| 12 | Platform | Future Android versions limit notification access further | Medium | High | Keep capture separate from the rest. Manual entry always works |
| 13 | Installing | Auto Blocker or new verification rules get in the way | Low | Medium | USB install. Free limited distribution account if needed |
| 14 | Technology | Room 3 is recent | Low | Medium | Prove it first. Room 2.8 as fallback |
| 15 | Cloud | Firebase limits, prices or products change | Medium | None for the MVP | No dependence on it |
| 16 | Upkeep | Yearly Android and library updates | High | Low | Few libraries, one module, good tests |
| 17 | Scope | Features pile up before the basics work | High | Medium | Roadmap 6 starts only after a month of real MVP use |

---

## 17. Open Questions and Decisions

### Decided

| Topic | Decision |
|---|---|
| Market and currency | India, rupees |
| Alert sources | Bank SMS, UPI apps and bank emails, read as notifications |
| Small payments | Bank email alerts, with quick manual entry as fallback |
| Storage | Phone only, with an encrypted backup file |
| Device | Galaxy S24+, Android 17, One UI 9 |
| Banks and cards | Kotak Mahindra Bank (UPI, RuPay credit card), Indian Overseas Bank (UPI), HDFC Bank (UPI, debit card) |
| Payment apps | Paytm, Google Pay, Samsung Pay |
| Messaging app | Samsung Messages |

### Needs your input

| # | Question | Needed for | Suggested answer |
|---|---|---|---|
| Q1 | Do Kotak, Indian Overseas Bank and HDFC each have your email address? `[MISSING: email registered with each bank]` | Roadmap 0 | None. Only you know this |
| Q2 | Which day does your week start on? `[MISSING: week start day]` | Roadmap 5 | None. A personal choice, changeable in Settings |
| Q3 | Does your month start on the 1st or on salary day? `[MISSING: month start day]` | Roadmap 5 | None. A personal choice, changeable in Settings |
| Q4 | Should credit card spending count when you buy or when you pay the bill? | Roadmap 3 | When you buy. It shows spending when it happens |
| Q5 | How long should original alert text be kept? | Roadmap 3 | 90 days, enough to check against statements |
| Q6 | What should the final app ID be? `[MISSING: app ID]` | Roadmap 1 | Something based on your own name or domain |
| Q8 | Where will you keep backups, and how often should the app remind you? `[MISSING: backup location and reminder interval]` | Roadmap 2 | Somewhere other than the phone |
| Q9 | Should medium-confidence payments count in totals before you review them? | Roadmap 3 | Yes, with a note. Leaving them out would understate spending |

### Settled by testing

- Are ordinary bank alerts ever hidden by Android 17?
- Do Gmail notifications include the amount?
- Do UPI apps notify you of payments you make?
- Does capture keep working after days without opening the app?
- Does Auto Blocker prevent installing over USB on One UI 9?
- What time window best separates duplicates from repeat payments?

---

## 18. Final Architecture Recommendation

### Minimum viable architecture

| Layer | Choice |
|---|---|
| Language and screens | Kotlin, Jetpack Compose |
| Structure | One module; one ViewModel per screen with a single state and defined events |
| Capture | Android's notification listener, feeding plain Kotlin parsing rules |
| Storage | Room 3 as the single source of truth, encrypted with SQLCipher |
| Key protection | Android Keystore |
| Settings | Jetpack DataStore |
| Backup | Password-encrypted file that you save where you like |
| Cloud, networking, images | None |

### Compared with the proposed stack

| Proposed | Recommended |
|---|---|
| Kotlin, Compose, Room | Kept |
| MVI and MVVM | Kept, as one combined approach |
| Encrypted SharedPreferences | Replaced by Keystore and DataStore, because it is deprecated |
| Firestore | Postponed to Roadmap 7, if ever needed |
| Coil | Postponed until receipt photos |
| Realtime Database, Ktor | Removed, with no use in this app |

### First milestone

**Roadmap 0: run the capture test on your Galaxy S24+, starting before 1 January 2027.**

It answers the one question that could change everything else: does your phone show enough readable payment alerts? Beginning before the SMS rule changes also gives you a direct before-and-after comparison, which cannot be recreated later.

**Before it starts you need to:**

1. Confirm that each bank has your email address (Q1).
2. Set Gmail to notify for bank emails.

### Overall verdict

Build it, on the condition that Roadmap 0 gives acceptable results. The technology is well understood, there is no running cost, and the design remains useful as a fast manual tracker even where automatic capture falls short. The main uncertainty is how many of your payments your banks and Android will let the phone show.

---

## Appendix: Sources

All checked on 15 December 2026. S2, S3, S6, S11, S12, S14, S42, S45, S49 and S50 are press, community or third-party sources, so treat them as less certain than official documentation.

| # | Source |
|---|---|
| S1 | [RBI, Commercial Banks – Responsible Business Conduct, Third Amendment Directions, 2026](https://www.rbi.org.in/Scripts/BS_CircularIndexDisplay.aspx?Id=13543) |
| S2 | [PSU Connect, SMS alerts up to ₹500](https://www.psuconnect.in/bank-news/new-bank-rule-no-mandatory-sms-alerts-for-payments-up-to-500-from-jan-1-2027) |
| S3 | [Digit, bank SMS alerts from 1 January](https://www.digit.in/news/general/your-bank-may-stop-sending-sms-alerts-from-january-1-here-is-how-you-can-keep-track-of-your-transactions.html) |
| S4 | [Android, NotificationListenerService](https://developer.android.com/reference/android/service/notification/NotificationListenerService) |
| S5 | [Android 15, changes for all apps](https://developer.android.com/about/versions/15/behavior-changes-all) |
| S6 | [Android Authority, how Android 15 hides codes](https://www.androidauthority.com/android-15-two-factor-authentication-codes-3492585/) |
| S7 | [Android, Manifest.permission](https://developer.android.com/reference/android/Manifest.permission) |
| S8 | [Android 17, changes for all apps](https://developer.android.com/about/versions/17/behavior-changes-all) |
| S9 | [Android 17, changes for apps targeting it](https://developer.android.com/about/versions/17/behavior-changes-17) |
| S10 | [Samsung, app management](https://developer.samsung.com/mobile/app-management.html) |
| S11 | [Don't Kill My App, Samsung](https://dontkillmyapp.com/samsung) |
| S12 | [Android Authority, restricted settings](https://www.androidauthority.com/android-15-restricted-settings-sideloading-3481098/) |
| S13 | [Google, restricted settings](https://support.google.com/android/answer/12623953) |
| S14 | [Sleevesight project, notification access test on a Galaxy S23 Ultra](https://github.com/wkusnierczyk/sleevesight/pull/123) |
| S15 | [Android developer verification FAQ](https://developer.android.com/developer-verification/guides/faq) and [overview](https://developer.android.com/developer-verification) |
| S16 | [Android, limited distribution accounts](https://developer.android.com/developer-verification/guides/limited-distribution) |
| S17 | [Android, StatusBarNotification](https://developer.android.com/reference/android/service/notification/StatusBarNotification) |
| S18 | [Android, Notification](https://developer.android.com/reference/android/app/Notification) |
| S19 | [Jetpack Security releases](https://developer.android.com/jetpack/androidx/releases/security) |
| S20 | [Android, EncryptedSharedPreferences](https://developer.android.com/reference/androidx/security/crypto/EncryptedSharedPreferences) |
| S21 | [DataStore releases](https://developer.android.com/jetpack/androidx/releases/datastore) |
| S22 | [Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3) |
| S23 | [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android) |
| S24 | [SQLCipher licence](https://www.zetetic.net/sqlcipher/license/) |
| S25 | [Android Keystore](https://developer.android.com/privacy-and-security/keystore) |
| S26 | [Android, Auto Backup](https://developer.android.com/identity/data/autobackup) |
| S27 | [Android, guide to app architecture](https://developer.android.com/topic/architecture) |
| S28 | [Android, offline-first apps](https://developer.android.com/topic/architecture/data-layer/offline-first) |
| S29 | [Firebase pricing](https://firebase.google.com/pricing) |
| S30 | [Firebase pricing plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans) |
| S31 | [Firestore quotas](https://firebase.google.com/docs/firestore/quotas) |
| S32 | [Firestore error codes](https://docs.cloud.google.com/firestore/native/docs/understand-error-codes) |
| S33 | [Firebase, choosing a database](https://firebase.google.com/docs/firestore/rtdb-vs-firestore) |
| S34 | [Cloud Storage for Firebase changes](https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024) |
| S35 | [Money Manager on Google Play](https://play.google.com/store/apps/details?id=com.realbyteapps.moneymanagerfree&hl=en&gl=IN) |
| S36 | [Money Manager, Data safety](https://play.google.com/store/apps/datasafety?id=com.realbyteapps.moneymanagerfree&hl=en&gl=IN) |
| S37 | [Realbyte website](https://www.realbyteapps.com/) |
| S38 | [Spendee on Google Play](https://play.google.com/store/apps/details?id=com.cleevio.spendee&hl=en&gl=IN) |
| S39 | [Spendee, Data safety](https://play.google.com/store/apps/datasafety?id=com.cleevio.spendee&hl=en&gl=IN) |
| S40 | [Spendee pricing](https://www.spendee.com/pricing/) |
| S41 | [Spendee, is it free?](https://www.spendee.com/help/is-spendee-free/) |
| S42 | [PennyWise on GitHub](https://github.com/sarim2000/pennywiseai-tracker) |
| S43 | [Android, Room database upgrades](https://developer.android.com/training/data-storage/room/migrating-db-versions) |
| S44 | [Google Play, SMS permission policy](https://support.google.com/googleplay/android-developer/answer/10208820) |
| S45 | [SamMobile, Auto Blocker](https://www.sammobile.com/news/one-ui-8-5-may-fix-one-of-auto-blockers-biggest-frustrations/) |
| S46 | [Android, Doze and App Standby](https://developer.android.com/training/monitoring-device-state/doze-standby) |
| S47 | [Android 16, changes for apps targeting it](https://developer.android.com/about/versions/16/behavior-changes-16) |
| S48 | [Room 2 releases](https://developer.android.com/jetpack/androidx/releases/room) |
| S49 | [UNI, SMS alerts up to ₹500](https://www.uniindia.com/business-economy/banking-sms-alerts-discontinue/271240) |
| S50 | [PennyWise AI, bank message parsers](https://github.com/sarim2000/pennywiseai-tracker) |
