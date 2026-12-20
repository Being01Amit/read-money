# Read Money: app design

**Date:** 15 December 2026
**Status:** the first version of the app is built from this design (see section 8). The plugin finished the Figma file on 16 December 2026.
**Figma file:** [Read Money – App Design](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H)

All people, shops and amounts in the design are made up. They come from [sample-ledger.json](../../design/sample-ledger.json).

## Status at a glance

Checked in the real Figma file on 16 December 2026, after the plugin ran.

| Part | In the Figma file |
|---|---|
| Screens | 118, in light and dark. The text on every screen matches the design file |
| Components | 53, plus 57 icons |
| Prototype | 16 journeys. Every link leads to a screen. Seven of the 636 planned links pointed a tab at its own screen, and Figma leaves those out |
| Documentation | Research, foundations and design documentation |

**Known problem**

- Six of the seven left-out links still have an invisible, unused tap area. Another run would add one more on Home and on Transactions.

### Run the plugin again

Only needed if the design file changes.

The plugin runs in a normal browser. The Figma desktop app is not needed.

1. Sign in to Figma in your browser.
2. Open the design with the plugin ready: [Read Money – App Design](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H?try-tool-resource-content-id=6fa09291-4f1c-4488-9143-7ff23d58b213&try-tool-resource-type=gen_tool).
3. In the plugin window, choose `docs/design/read-money-design.json`, then **Build the design**.
4. Choose **Save pictures and report**, and put `read-money-check.zip` in `docs/design/`. If saving is blocked, use **Copy report**.

The plugin has no network access in its code. It asks Figma to save a version first. It can be run again, because it replaces only what it made. If a step fails, the others still run, and the report says why.

**Sharing:** this Figma file could be opened without signing in. Anyone who has the link can view it until you change that under **Share**.

| File | Purpose |
|---|---|
| `docs/design/read-money-design.json` | Every screen, link and page the plugin builds |
| `docs/design/figma-plugin/` | Source of the plugin in your Figma account |
| `docs/design/figma-generator/` | Makes the design file again if something has to change |
| `docs/design/figma-scripts/` | Record of what was already run. Do not run these again |

---

## 1. Previous session summary

**Context used:** SCP project `read-money` (two sessions, nothing cut off) and `docs/personal-expense-manager-exploration.md`.

**Decisions made on 15 December 2026**

| Topic | Decision |
|---|---|
| Look | Passbook: ink blue, pale passbook blue, marigold, Anek Latin, light and dark |
| Navigation | Four tabs: Home, Transactions, Reports, Accounts. Replaces the three tabs in section 9 of the exploration document |
| Taste | Not installed, so not used |

**Requirements that shaped the design**

- No balances. The app shows Spent, Received and Net, because a calculated balance would look exact and be wrong.
- Spending is expenses minus refunds. Moves between own accounts never count.
- Unfinished periods compare the same number of days.
- Payments that need review count in totals. Payments on hold do not.
- Colour is never the only signal, and text must grow to 200%.

**Proposals that change the project**

| Proposal | Why | Effect |
|---|---|---|
| A **Paid with** field on each transaction | Comparing payment apps is impossible without it. Today the app is known only when an alert comes from that app | New optional field in the data model |
| FR-31 and FR-32 move forward | The Accounts tab and custom dates depend on them | Both were Phase 2 |

**Missing information:** app ID, backup reminder interval, how long alert text is kept, and whether payment apps notify you of your own payments.

## 2. Design research

| Source | Result |
|---|---|
| UI UX Pro Max | Usability, touch, contrast and chart rules used. Its finance style (glass effects on dark, donut charts) was rejected because the brief rules it out |
| Exploration document, section 4 | Money Manager and Spendee: keep transfers and refunds out of spending |
| Dribbble | Four expense concepts found by search. None compares banks with payment apps |
| Mobbin | Refused: needs a paid plan |
| Taste | Not installed |
| Canva, Apify | Not used |

The searches found no app that clearly documents a comparison by bank and by payment app. This says what was found, not that none exists.

**Patterns adopted**

| Pattern | Why |
|---|---|
| One period switch for everything below it | Figures on one screen never disagree |
| Full-width ruled lines instead of cards | Easier to scan, and it looks like a passbook |
| Differences in rupees, with the dates named | Clearer than a percentage with an arrow |
| Filter sheets that show a count beside each choice | You see the result before choosing |
| Two bars per source: payments and money | Often used and expensive are different things |

In the sample data, Kotak Bank is used most (23 payments) while HDFC Bank carries the most money (₹18,434). One combined chart would hide that.

## 3. Design system

### Colour

| Role | Light | Dark |
|---|---|---|
| Page / surface | `#F2F5FC` / `#FFFFFF` | `#0F1530` / `#182044` |
| Ink: spending, titles, main buttons | `#23307A` | `#AEBBFF` |
| Text / secondary text | `#161D3F` / `#55608A` | `#E9ECFA` / `#A3ADD3` |
| Marigold: today, needs attention | `#E5A11C`, text `#8A5A00` | `#F0B544` |
| Money in | `#0B7A5E` | `#5FD0AE` |
| Error only, never spending | `#B3261E` | `#FFB4AB` |
| Sources, fixed order | `#3F51C8 #C77A00 #8E3FA8 #5B8C1E #A83A6E` | `#7688F0 #C08A1C #A765C4 #7BA03A #C75F93` |

Figma Starter allows one mode per variable collection, so dark is a second collection with the same names.

### Type

| Use | Typeface | Sizes |
|---|---|---|
| Text and large amounts | Anek Latin | 12, 14, 16, 18, 22, 28, 40 |
| Amounts in lists, tables and charts | Noto Sans | 12, 13, 15 |

Anek Latin has uneven digit widths: its 1 is about 40% narrower than its 0. Columns of amounts would look ragged, so they use Noto Sans. Both fonts must ship inside the app, because it has no internet access.

### Space, shape, icons and motion

- **Space:** 4, 8, 12, 16, 24, 32, 48.
- **Corners:** 4 bars, 12 surfaces and buttons, 24 sheets, full for chips.
- **Shadow:** only what floats: the navigation bar with its add button, messages and sheets.
- **Navigation bar (17 December 2026):** a floating pill with icons and names, and a round add button beside it, on all four tabs. It replaces the full-width bar and the wide "Add payment" button, which covered payments and pushed messages into the page. The pill is 60 high, 12 from the sides and 8 above the system bar. The highlight fills the chosen tab and slides in 250 ms. Each tab is as wide as its name needs and at least 48. Names grow to 120%, and stay at 12 on screens under 360 wide. The Figma file still shows the old bar.
- **Icons:** Material Symbols Rounded.
- **Source badges:** monograms, not logos. Squares are banks, cards and cash. Circles are payment apps.
- **Motion:** 150 ms feedback, 250 ms expand and sheets, 300 ms screen changes. With reduced motion, only a fade.

### Charts

- **Month strip:** one column per day on a ruled line. Today is marigold, and a green tick marks days money came in.
- **Days far above the rest:** the column is broken and its amount is printed. Rent day is ₹12,652 and the next highest day is ₹2,840.
- **Earlier period:** an outline, so it differs by shape as well as colour.
- No donuts and no double axes.

### Component inventory

| Group | Components |
|---|---|
| Actions and controls | Button, Icon button, Add button, Filter chip, Segment, Period switch, Direction switch, Tab, Source tabs, Switch, Status tag |
| Navigation and bars | Navigation item, Navigation bar, Status bar, Gesture bar, Top bar for tabs, Top bar for inner screens |
| Transactions | Source badge, Category icon, Transaction row, Day header, Section header, Money figure |
| Charts and comparisons | Chart bar, Broken chart bar, Share segment, Legend item, Source row, Category row, Comparison line |
| Inputs, lists and sheets | Text field, Search field, List item, Choice row, Sheet header, Period stepper, Number keypad, Calendar |
| Feedback and states | Banner, Snackbar, Dialog, Empty state, Loading, Original alert, Setup progress |
| Charts with sample data | Month strip, Week chart, Seven days, Ten days, Share strip |

## 4. Figma deliverable

Starter allows three pages per file, so your six page names become sections on three pages.

| Page | Sections after the plugin has run |
|---|---|
| 1, 2, 6 | 1 Design Research, 2 Foundations and Design Tokens, 6 Design Documentation |
| [3](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H?node-id=1-2) | Components and Variants |
| [4, 5](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H?node-id=1-3) | 4.1 to 4.14 Application Screens, 5 Interactive Prototypes |

| Section | Screens | Section | Screens |
|---|---|---|---|
| 4.1 Home | 5 | 4.8 Accounts | 13 |
| 4.2 Transactions | 22 | 4.9 Setup | 5 |
| 4.3 Payment details | 6 | 4.10 Settings and data | 12 |
| 4.4 Add and edit | 4 | 4.11 Phase 2 | 2 |
| 4.5 Review | 6 | 4.12 Dark theme | 10 |
| 4.6 Reports | 12 | 4.13 Light theme, full length | 6 |
| 4.7 Categories | 6 | 4.14 Size checks | 8 |

**Repairs the plugin makes to existing work**

- Category icons in payment rows are pure black in the file instead of ink blue.
- Bars and charts now stretch with the screen width.
- Filtered totals say which days they cover.
- The date filter gets its missing result screen.

**Limits:** Starter has no prototype variables or conditions, so filters, search and dates follow prepared choices. Three payments open in full: Highway Fuels, Priya S. and NTB.

## 5. UX and interaction documentation

**Structure:** four tabs. Payment details, review, search, settings and sheets open above them. Back returns to the same scroll position.

**Journeys in the prototype**

1. Move between the four tabs.
2. A day, its payments, one payment.
3. Add a payment.
4. Clear three payments to review.
5. Reports by day, week, month and chosen dates.
6. A category and its payments.
7. Compare banks and payment apps.
8. Filter, search and clear.
9. Change a category and remember it.
10. First-run setup.
11. Back up, restore, delete.
12. Alerts stopped, then reconnect.
13. Three loading states and one empty week.

**Accounts tab:** one payment has both a bank and an app, so there are two separate views, and each adds up to all spending. "App not known" is always shown as its own part.

**Filters:** each chip opens one sheet. A chosen filter replaces the chip's label and can be removed there. The count and total appear above the list.

**Charts:** sliding a finger along the month strip reads any day. The heading line changes, so nothing covers the chart.

## 6. Design validation

Everything was built in a stand-in for Figma that uses a real browser's layout and the same fonts. Its drawing of Home matched the real Figma picture closely. The final plugin was then compared with that build: 116 of 121 pages matched in every layer, and the other 5 differ only in one tap area that was widened on purpose. **These results are from the stand-in, not from Figma.**

| Check | Result |
|---|---|
| Ledger arithmetic | Passed. Every breakdown adds up in all four periods |
| Amounts on the screens | Passed. 1,172 amounts read. 28 figures were outside the ledger's own summary, and each was matched to a second calculation or to the sample budgets |
| Prototype links | Passed. 636 links, none broken, no dead ends, every screen can be reached |
| Colours and text styles | Passed. Every colour is linked to a token. Only the 200% drawings have text without a style |
| Running twice | Passed. Same result, no duplicates |
| Links refused inside components | Passed. The plugin adds clear tap areas instead |
| Text contrast | Passed. Every text pair measured is at least 4.5:1 in both themes |
| Source colours for colour-blind users | Passed in both themes |
| 360 and 412 wide | Passed by eye for Home, Accounts and Reports |
| Text at 200% | Drawn for Home and Accounts. Android's own scaling still has to be tried on the phone |
| Touch targets | 48 dp, except filter chips (36) and period buttons (40), which sit in a 48 dp area |
| Compose feasibility | Proven. The first version is built |

**Not checked:** most prototype journeys played by hand, TalkBack, and use by a real person.

## 7. Completion summary

"Ready" means built in the Figma file on 16 December 2026. The bank and app comparison and the bank filter were also played there.

| # | Your verification point | State |
|---|---|---|
| 1 | Previous session retrieved | Done |
| 2 | Project requirements respected | Done, with the proposals in section 1 |
| 3 | UI UX Pro Max and Taste considered | Partly. Taste is not installed |
| 4 | External references researched | Partly. Searches only, and Mobbin refused |
| 5 | Figma file created | Done |
| 6 | All major screens | Ready |
| 7 | Reusable, consistent components | Done |
| 8 | Bank and app comparisons | Ready |
| 9 | Income and expense clearly different | Ready |
| 10 | Period filters work in the prototype | Ready, with prepared dates for Custom |
| 11 | Chart labels, legends and states | Ready |
| 12 | Navigation and journeys connected | Ready |
| 13 | Purposeful motion | Ready |
| 14 | No generic AI look | Reviewed by Claude only |
| 15 | Practical in Compose | Done. The first version is built |

**Unavailable:** Taste, Mobbin, a fourth Figma page, theme modes, prototype variables, and further use of the Figma connection this month.

**Open decisions:** app ID, backup reminder interval, how long alert text is kept, and the Paid with field.

## 8. The app, first version

Built on 15 December 2026 in `app/`, from the [build plan](../plans/2026-12-15-read-money-app.md).

**In it:** Home, Transactions, search, payment details, add and edit, Reports, Accounts, categories, accounts and cards, settings, encrypted storage, backup, restore and delete everything.

**Added on 16 December 2026, with automatic capture:** setup, alert sources, the review list, "alerts stopped", the original alert text, "Use this every time?", refund links, and finding earlier payments. See section 9.

**Where the app differs from the design**

| Design | App | Why |
|---|---|---|
| Choosing a category needs Save | One tap applies it, with Undo | Fewer taps |
| Add payment has no Paid with | It has one, except for cash | Without capture, nothing else can fill it |
| Filtered total shows only the amount | Says "spent" when the list is mixed | The list also holds income and moves |
| Switches on one line at any text size | Two lines from 140% text | Words were cut off |
| Recent searches | Forgotten when the app closes | Nothing private outside the encrypted database |
| No backup reminder | Every 14 days, can be changed | Was an open decision |

## 9. Automatic capture

Built on 16 December 2026 from sections 4.5 and 4.9 of the design.

**Where the app differs from the design**

| Design | App | Why |
|---|---|---|
| Home says nothing while access is off | A message at the top: payments are not being recorded, with **Turn on** | An empty Home looked as if all was well |
| No screen for past payments | **Find earlier payments**, in Settings, Alert sources, setup and the empty Home | You asked for it |
| Any sender can be offered | Only business names whose message reads like a payment | Otherwise every advertiser would be listed |
| A list of 8 apps | Only the apps that are on the phone | No switches without effect |
| Review has three questions | Also: rupee amount for foreign money, a missing amount, and a move between your accounts | These cases had no screen |
| "Ignore this alert and others like it" | "Remove it and ignore this alert" | The app does not guess which others are alike |
| A payment to a person needs review | It is saved as confirmed and uncategorised when the bank's wording is known | Section 6 of the exploration document. The total is right either way |

**Good to know**

- A category is remembered from a payment's own page and from Review. Changing it in **Edit payment** affects only that payment.
- "From now on" applies to later payments. Earlier ones stay as they are.
- Android 17 does not always tell the app when it ends the alert service. The app checks each time you open it.

**Not checked yet:** Samsung Messages, the bank and payment apps, Gmail with a real bank email, One UI battery settings, and TalkBack on the new screens. These need the S24+.
