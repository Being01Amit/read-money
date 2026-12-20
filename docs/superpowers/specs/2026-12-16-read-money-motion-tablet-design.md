# Read Money: motion, loading and tablet design

**Date:** 16 December 2026
**Status:** approved on 16 December 2026. All three stages are built in Figma, and then in the app on the branch `app-motion`. See "Result in the app".
**Figma file:** [Read Money – App Design](https://www.figma.com/design/lKSAEIro4nBS76hDe2S42H)
**Builds on:** [the app design](2026-12-15-read-money-ui-design.md). Where this document says nothing, that one still applies.

## 1. Purpose

Turn the 118 still screens into an animated phone prototype and a separate tablet prototype. They serve as the guide for adding motion and tablet support to the app later.

**Goals**

- Every chart, screen change, sheet, dialog and loading state has a defined motion that can be seen in Figma.
- The app has a real layout for tablets, landscape, split screen and resized windows.
- Everything can be built in Jetpack Compose.

**Not included**

- Kotlin code or any change to `app/`.
- Donut and pie charts. Close amounts are hard to compare in them, so the share strip does that job.
- New features, apart from the running total chart in section 4.
- Layouts for foldable hinges, TV, watch or desktop mode.

**It has failed if**

- an amount on screen is ever false, even for a moment during an animation
- the tablet screens are the phone screens stretched
- motion makes a common task slower
- the existing 118 screens or their links break

## 2. Approaches

| Approach | Trade-off | Result |
|---|---|---|
| Matching layers move between states (Smart Animate) | Already works in this file, reacts to taps and carries over to Compose. Needs extra in-between states | **Chosen by you** |
| Figma's timeline animations | Finer control, but not tested in this file or through the plugin | Not used |
| Video or Lottie clips | Smooth, but cannot react to taps or filters | Not used |

## 3. Motion

### Rules

1. Motion explains a change. Nothing moves only for decoration.
2. Amounts appear at their true value. They fade in and never count up.
3. No bouncing and no springs that overshoot.
4. Nothing moves for longer than 400 ms, except loading.
5. The user can tap at any time. Motion never blocks input.

### Timings

| Name | Time | Easing | Used for |
|---|---|---|---|
| Feedback | 150 ms | Ease out | Presses, chips, tabs, switches, amounts fading in |
| Move | 250 ms | Ease out | Sheets, dialogs, filter panels, chart changes |
| Leave | 200 ms | Ease in | Closing a sheet or dialog |
| Screen | 300 ms | Ease out | Opening and leaving an inner screen |
| Draw | 400 ms | Ease out | A chart drawing for the first time |

### Navigation

| Change | Motion | Reduced motion |
|---|---|---|
| Between the four tabs | Content cross-fades in 150 ms. The selected pill slides to the new tab in 250 ms | Cross-fade, pill changes at once |
| Open an inner screen | Slides in from the right, 300 ms | Cross-fade, 150 ms |
| Back | The exact reverse | Cross-fade, 150 ms |
| List to payment details | The payment's icon and amount move into place, the rest fades in, 300 ms | Cross-fade |
| Bottom sheet | Rises from the bottom while the background dims, 250 ms. Closes in 200 ms | Fades in place |
| Dialog | Fades in and grows from 95% to 100%, 250 ms | Fades in place |
| Category row opens or closes | Height changes and the arrow turns, 250 ms | Changes at once, details fade |
| Segment or source tab | The selected background slides, 250 ms | Changes at once |

## 4. Charts

### Behaviour

| Chart | First opening | Change of period or filter | Selection |
|---|---|---|---|
| Month strip, week, seven days, ten days | Bars grow from the ruled line, 400 ms | Same number of bars: each bar moves to its new height. Different number: old bars fade out and new ones grow, 250 ms | The tapped bar turns ink, the others turn pale, and the heading line shows its date and amount |
| Amount bars (spent, received, earlier period) | Grow from the left, 400 ms | Change length, 250 ms | None |
| Share strip | Parts fill from left to right, 400 ms | Parts change width, 250 ms | The tapped part keeps its colour, the others fade to 40%, and its row below is highlighted |
| Bank and payment app rows | Both bars grow from the left, 400 ms | Change length, 250 ms | Opens the source |
| Running total (new) | Lines are revealed from left to right, 400 ms | Cross-fade, 250 ms | A marker moves to the tapped day and both amounts show in the heading line |

- All bars of a chart move together, with no delay between them.
- Axis labels and amounts are in place from the start. They do not move.
- The broken bar on rent day keeps its printed amount throughout.
- **First opening only:** the full drawing plays the first time a chart is seen after the app starts. Coming back to a tab shows the finished chart.

### New chart: running total

It compares spending so far this month with the same point last month. It goes on Reports, Month view, below the month strip.

- This month is a solid ink line that stops today. Last month is a dashed pale line for the whole month, so they differ by shape as well as colour.
- It starts at ₹0 and uses one scale. Both lines are labelled at their ends, so no legend is needed.
- Heading line: "₹30,380 by 15 December, ₹688 more than by 15 November".
- Values come from the sample ledger: ₹30,380 and ₹29,692 on day 15, and ₹39,887 at the end of November. Held payments are left out, as everywhere else.
- It appears on Month only. A finished month is compared with the month before it only if the sample data has that month, so November does not show this chart.
- At 200% text, or for TalkBack, it is the heading line plus a table of days and amounts.

## 5. Loading

### Loading icon

A small passbook page with three ruled lines. The lines fill one after another from left to right, and the last one is marigold. One cycle takes 1.2 seconds, followed by a 0.4 second pause. With reduced motion, the page stands still with all lines drawn and the words "Opening your payments".

### When each state shows

| State | Shows when | Look |
|---|---|---|
| Opening the app | The encrypted database takes longer than 300 ms to open | Loading icon in the middle of the page colour |
| First load of a screen | No content yet after 300 ms | Skeleton of that screen |
| Refresh | Content is already there | Content stays. A thin line under the top bar shows progress |
| Pull to refresh | The user pulls Home or Transactions down | The passbook lines fill as the user pulls, then run until done |
| Inline | One part is still loading | Small three-line icon in that part |
| Button | An action has started | The button keeps its size, the label changes (for example "Saving…") and the small icon appears |

The app has no internet access. Pull to refresh therefore means "check for alerts that were missed", and ends with "Up to date" or "2 payments added".

### Skeletons

- One for each: Home, Transactions, Reports, Accounts and payment details, on phone and tablet.
- Every block has the size and place of the real content. **Repair:** today's chart skeleton is 96 high and the real chart is 164, so the page would jump.
- They fade gently between two tones, 1.2 seconds each way. With reduced motion they stand still.
- Anything shown stays for at least 400 ms, so it never flashes.

## 6. Responsive layout

### Window sizes

The layout follows the window, not the device. These are [Android's width classes](https://developer.android.com/develop/adaptive-apps/guides/use-window-size-classes).

| Width | Navigation | Content |
|---|---|---|
| Under 600 | Bar at the bottom | One column, as today |
| 600 to 839 | Rail at the side, 80 wide, icons with labels | One main column. Short sections sit in pairs |
| 840 to 1199 | Rail | Two panes. Filters are chips above the list |
| 1200 and up | Rail | Two panes, and Transactions also shows its filters all the time |

When the window is **under 480 high**, such as a phone on its side, it uses the rail even below 600 wide. The month's figures sit beside the chart instead of above it.

There is no navigation drawer. Four destinations fit in a rail.

### Screens on a tablet

Home at 1280 wide:

    +------+-----------------------------+--------------------+
    | Home | 3 payments to review        | Recent payments    |
    | Trns | Spent  Rs 30,380            |  NTB        Rs 335 |
    | Rpts | month strip                 |  Nandini    Rs 220 |
    | Accs | Received | Net | Today | Wk | Banks and apps     |
    |      | Where it went               |                    |
    |  +   |                             |                    |
    +------+-----------------------------+--------------------+

Transactions at 1280 wide:

    +------+-----------+----------------------+---------------+
    | rail | Filters   | 6 payments  Rs 18,434| Highway Fuels |
    |      | Category  |  Home Needs          | Rs 1,650      |
    |      | Bank [x]  | >Highway Fuels       | details       |
    |      | App       |  Saffron Kitchen     | original alert|
    |      | Dates     |                      |               |
    +------+-----------+----------------------+---------------+
      80       240              460                  500

| Screen | 600 to 839 | 840 and up |
|---|---|---|
| Home | Received and Net beside Today and This week | Figures and chart on the left, recent payments and banks on the right |
| Transactions | List with chips. Payment opens as a full screen | List beside details. The chosen row stays highlighted |
| Reports | Money in and out beside running total | Month strip beside running total, then money in and out beside categories |
| Accounts | Tabs for banks and apps, as on the phone | Banks and cards beside payment apps. Each still adds up to all spending |
| Review | Full screen | List of payments to review beside the question |
| Settings | Full screen | List of settings beside the chosen one |
| Add and edit | Dialog, 560 wide | Dialog, 560 wide |

### Components

| Component | How it adapts |
|---|---|
| Navigation | Bar or rail. The add button sits beside the floating bar, and at the top of the rail |
| Figures | Two per row under 600, four per row from 600 |
| Charts | Fill their pane, up to 720 wide. Height stays 164. Labels never shrink below 12 |
| Payment list | Fills its pane, up to 720 wide. From 600, bank and app get their own columns |
| Filters | Chips below 1200, panel from 1200 |
| Sheets | Sheet below 600, dialog from 600, at most 560 wide |
| Dialogs | Screen width less 48, at most 560 wide |
| Spacing | Page margin 16 below 600, 24 from 600, 32 from 1200 |
| Text | Sizes do not change with the window. Only the user's font size changes them |

### When the window changes size

- The chosen payment, filters, period and scroll position are kept.
- Going from two panes to one shows the details if a payment was chosen, otherwise the list.
- A sheet that is open becomes a dialog, and the other way round.
- The layout changes at once. It does not animate while the user drags the edge.

## 7. What is added to Figma

Figma Starter allows three pages, so new work goes into sections on the existing pages.

| Page | New sections |
|---|---|
| 1, 2, 6 | 7 Motion, 8 Responsive layout. Both are short guides |
| 3 | Motion components, Loading components, Tablet components |
| 4, 5 | 4.15 Opening and loading, 4.16 Motion states, 4.17 Tablet landscape, 4.18 Tablet portrait, 4.19 Window sizes, 4.20 Tablet dark, 5.2 Tablet prototype, 5.3 Reduced motion |

### Screens

Today's date in all of them is Tuesday 15 December 2026, with the same sample ledger.

| Section | Screens |
|---|---|
| 4.17 Landscape, 1280 × 800 | Home: normal, 12 December chosen, loading. Transactions: Highway Fuels open, Priya S. open, HDFC Bank, Groceries, app not known, 1 to 10 December, money in, no results, search for Green Leaf, loading. Reports: month, 12 December chosen, week, day, custom dates, loading. Accounts: month, week, day, custom dates, HDFC Bank open, loading. Review: one payment, all caught up. Add payment. Change category. Settings: backup open, alert sources open. Delete everything |
| 4.18 Portrait, 800 × 1280 | Home, Transactions, payment details, Reports, Accounts |
| 4.19 Window sizes | 640 × 800 split screen: Home, Transactions. 960 × 800 window: Home, Transactions. 832 × 384 phone on its side: Home, Transactions |
| 4.20 Dark, landscape | Home, Transactions, Reports, Accounts |

That is 47 tablet and window screens. The motion states in 4.15 and 4.16 are extra, and their number depends on the test in section 8.

### Prototypes

- **Phone:** the 16 existing journeys stay. They gain the new motion, and an opening from loading icon to skeleton to Home.
- **Tablet:** its own start screen and journeys: the four tabs, list and details, filters, Reports by period, banks beside apps, review, add a payment, settings.
- **Reduced motion:** a short journey through Home, Reports, a filter sheet and a payment.

Filters, dates and search follow prepared choices, as on the phone. Anything on a tablet screen that has no prepared result does not look tappable. Real filtering needs prototype logic that this plan probably does not include.

## 8. How it is built

The plugin **Read Money design builder** does all changes. The Figma connection's monthly limit is not used.

| Stage | Contents | Finished when |
|---|---|---|
| 1. Motion and loading | Timings, navigation motion, sheets, loading icon, skeletons, reduced motion, guide 7 | Checked in the real file |
| 2. Charts | Drawing, changing, selecting, running total chart | Checked in the real file |
| 3. Tablet | Components, 47 screens, tablet prototype, guide 8 | Checked in the real file |

Stage 1 starts with a **small test in the real file**: one chart that draws itself, one sheet that rises and one sliding tab pill. If one of these does not work in the prototype, I tell you and propose a replacement before building the rest.

**Your part:** for each run, choose the file for that stage in the plugin window in Chrome. Each stage has its own file, so the 118 finished screens are not rebuilt. Expect several runs.

**Safety:** the plugin saves a version first and replaces only what it made. Home's corrected navigation bar must stay as it is. The six unused tap areas are removed in stage 1.

### Result of stage 1

Built and checked in the real file on 16 December 2026.

| Check | Result |
|---|---|
| Steps, links, changes | 13 steps, 308 links and 179 changes, none failed or missing |
| Finished screens | 115 of 118 have the same text, size and place. The other 3 are loading screens that got new skeletons |
| New screens | 42: opening and loading 8, motion states 27, reduced motion 7. Plus guide 7 |
| Played in Chrome | Opening the app, tabs, period switch, bank filter sheet, Delete everything, pull to refresh, the reduced journey |
| Not played | Every other filter sheet, saving a payment, the refresh line, opening a category |

**What the test showed about Figma**

- A bar that changes height is drawn as two shapes while it moves. Bars therefore keep their size and slide up from behind the line, inside a frame that clips them. Stage 2 uses this.
- Layers with the same name on two screens move into each other. Each tab therefore names its own content.
- A chart that has drawn itself stays drawn when you come back, as the design asks.

**Where it differs from this design**

| Design | Figma | Why |
|---|---|---|
| A payment's icon and amount move into its details | The details slide in, as before | The details screen has no icon, and the row sits at a different height on each screen |
| A dialog grows from 95% | It fades in | Figma would reflow the text instead of scaling it |
| Tab content fades in 150 ms, the pill slides in 250 ms | Both take 250 ms | One tap has one time in a Figma prototype. Use the two times in the app |

### Result of stage 2

Built and checked in the real file on 16 December 2026.

| Check | Result |
|---|---|
| Steps and links | 456 links, none failed or missing |
| New screens | 20: one drawing screen for each of 18 charts, and 2 with a part of a share strip chosen. Plus guide 7.1 |
| Covers | All 189 lie on their bars within a pixel |
| Skeletons | 253 of 257 blocks match. 4 in the chart legend are slightly off sideways |
| Finished screens | 112 of 118 unchanged. 3 have new skeletons, and 3 month reports gained the running total |
| Played in Chrome at 60 frames a second | Month, week and share strip drawing, no replay on return, a chosen day, a chosen bank, Back after a dialog |
| Not played | Day, custom dates, November, payment apps, category and source charts, the running total drawing |

**Where it differs from this design**

| Design | Figma | Why |
|---|---|---|
| Bars change to their new height when the number of bars stays the same | The old chart fades and the new one draws | One way for every change of period |
| The running total sits right below the month strip | It comes after Money in and out | It would push Money in and out off the first screen |
| A chart draws when it is first seen | Charts below the first screen are finished from the start | A prototype cannot tell what has been scrolled into view |
| The running total is a line | A line that rises in steps | Money is spent on days, so a slope would show amounts that never existed |

The dark, full-length and size-check copies of Reports do not have the running total.

### Result of stage 3

Built and checked in the real file on 16 December 2026.

| Check | Result |
|---|---|
| New screens | 47 tablet and window screens, plus the tablet start screen: landscape 32, portrait 5, other windows 6, dark 4. Plus guide 8 |
| Links | 371, none missing. Every tablet screen can be reached and left |
| Earlier screens | All 180 unchanged |
| Cut off text | None of 3,985 texts reaches outside its pane |
| Amounts and bars | Every amount is one the phone shows, and every bar keeps its share |
| Played in Chrome | The four tabs, a payment beside the list, the HDFC Bank filter, Reports by week, Add payment and closing it |
| Not played | Portrait, dark, other windows, review, settings, search, loading |

**Where it differs from this design**

| Design | Figma | Why |
|---|---|---|
| Sides of 24 or 32 | 16 inside each pane | The sections are the finished phone ones. The guide gives the sizes for the app |
| Resized to 600, 839, 840, 1199 and 1200 | Drawn at 640, 800, 960 and 1280 wide, and 832 by 384 | The exact edges are not drawn |
| A sheet rises, also on a tablet | A dialog fades in | As section 3 says for dialogs |
| Charts draw themselves | Tablet charts are finished from the start | Not repeated for every tablet screen |
| Add payment opens over any tab | Over Home | One prepared screen |

### Result in the app

Built on 16 December 2026 after you asked for it, so "Kotlin code" under "Not included" no longer applies. No new libraries.

| Part | Where |
|---|---|
| Timings, reduced motion | `ui/theme/Motion.kt` |
| Window sizes | `ui/Window.kt` |
| List beside details, forms as dialogs | `ui/Scenes.kt` |
| Rail, sheets and dialogs | `ui/components/Frames.kt` |
| Loading icon, skeletons, pull to refresh | `ui/components/Loading.kt` |
| Charts | `ui/components/DayChart.kt`, `RunningChart.kt`, `Drawing.kt` |

| Check | Result |
|---|---|
| Tests on the emulator | 78 of 78, twice in a row. 9 are new |
| Unit tests | All pass. They cover the running total and every window edge: 599, 600, 839, 840, 1199 and 1200 |
| Looked at on the emulator | 1280 × 800, 960 × 800, 800 × 800, 640 × 800, a phone on its side, a phone, dark, 200% text |
| Motion | Tabs, screen change, period change and first drawing photographed halfway, with Android's animations slowed ten times |
| Release build | Opens, and all four tabs and Settings load |
| Not checked | A real phone or tablet, TalkBack, dragging a window edge, frame rate |

**Where it differs from this design**

| Design | App | Why |
|---|---|---|
| A payment's icon and amount move into its details | The details slide in | As in Figma: the details have no icon |
| A sheet takes 250 ms to open | Material's own motion | The library does not let an app change it |
| Closing a sheet by a choice slides it down | It fades out in 200 ms | Sheets close from many places. Dragging still slides |
| Reduced motion cross-fades | Changes happen at once | Android's "Remove animations" also removes fades |
| A thin line under the top bar while refreshing | Only the passbook icon | Nothing refreshes by itself |
| Forms are dialogs from 600 wide | Whole screen when the window is under 480 high | The number pad needs the height. It stands beside the form there |

## 9. Checks

Each stage is checked in the real Figma file, not only in the test setup.

| Check | How |
|---|---|
| Amounts | Every amount on new screens and states matches the sample ledger |
| Text and links on the existing 118 screens | Unchanged, apart from the changes listed here |
| Links | None broken, no dead ends in any prototype |
| Nothing cut off or too wide | Measured on every screen. The four tabs are also resized to 600, 839, 840, 1199 and 1200 wide |
| Skeletons | Same size and place as the loaded content |
| Motion | Every type in sections 3 to 5 played in Chrome |
| Contrast and touch size | At least 4.5:1 for text, at least 48 dp to tap |
| Compose | Each motion and layout is matched to a Compose feature in the guides. This shows it is possible, not that it was built |

**Cannot be checked in Figma:** smoothness on a real phone, TalkBack, and dragging a window edge.

## 10. Choices I made

Change any of these before approving.

1. No donut or pie charts, although your brief asks for them.
2. Amounts fade in instead of counting up, although your brief asks for animated values. Counting would show false amounts.
3. Pull to refresh means checking for missed alerts.
4. A rail at every size from 600, and no drawer.
5. The running total chart is new, because nothing else needs a line.
6. Dark tablet screens only for the four tabs.

**Left to the builder:** layer names, the number of in-between states, exact skeleton blocks and the order of work inside a stage.
