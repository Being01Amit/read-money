# Read Money Motion and Loading (Stage 1) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Prove the motion technique in the real Figma file, then add navigation motion, the loading system and a reduced-motion journey to the phone prototype.

**Architecture:** A new kind of design file, a *pack*, adds its own components, sections and links to the finished file. The plugin clears and rebuilds only what that pack made, so the 118 existing screens keep their IDs and any hand edits. Packs are drawn in the browser stand-in, saved as JSON, then built by the plugin.

**Tech Stack:** Figma Plugin API (TypeScript, no libraries), Node 24 without packages, headless Chrome for tests.

**Spec:** [motion, loading and tablet design](../specs/2026-12-16-read-money-motion-tablet-design.md)

## Stages

Charts (stage 2) and tablet (stage 3) each get their own plan after this stage is checked in Figma, because the test in Task 3 decides how both are built. Their scope is fixed by the spec.

| Stage | Pack file | Starts from |
|---|---|---|
| 1, this plan | `read-money-spike.json`, `read-money-motion.json` | Today's file |
| 2 Charts | `read-money-charts.json` | The drawing technique from Task 3 |
| 3 Tablet | `read-money-tablet.json` | Screens of any size in the generator, which stage 3 adds first |

## Global Constraints

- Do not change `app/`. Leave the existing edit in `Tables.kt` alone and never stage it.
- Amounts appear at their true value and never count up.
- Feedback 150 ms ease out. Move 250 ms ease out. Leave 200 ms ease in. Screen 300 ms ease out. Draw 400 ms ease out.
- No bouncing or overshoot.
- Colours and text styles come from the existing tokens.
- Figma Starter: three pages, one mode per variable collection, no prototype variables or conditions.
- Home's navigation bar stays at the bottom.
- All Figma changes go through plugin `6fa09291-4f1c-4488-9143-7ff23d58b213`. Use Chrome, not the built-in browser.
- The user chooses the pack file in the plugin window. The tools cannot.
- Commit locally after each task, by path. Never push.

## Review Focus

- The pack is run in the wrong file, or before the base design exists: the plugin says what is missing and changes nothing. (Task 2)
- The pack is run twice: no duplicates, and the same result. (Task 2)
- The user has moved or renamed a layer by hand: that link is listed in the report, and the rest is still built. (Task 2)
- A tap during a loading screen: the navigation bar works, and the timer does not pull the user back. (Task 6)
- The old design file is chosen by mistake after a pack was built: the plugin refuses, because it would delete the screens the pack links to. (Task 2)

## Files

All paths are under `docs/design/`.

| File | Responsibility |
|---|---|
| `figma-generator/test.mjs` (new) | Builds the test page, serves it, runs it in headless Chrome, prints results |
| `figma-generator/tests/*.js` (new) | The tests, run inside the page |
| `figma-generator/packs/spike.js`, `packs/motion.js` (new) | Draw each pack in the stand-in |
| `figma-generator/pack-tools.js` (new) | `definePack`, `link2`, `serializePack` |
| `figma-generator/figma-stand-in.js` (change) | Component reactions, timers, and checks on transitions |
| `figma-plugin/code.ts` (change) | Reads packs |
| `figma-generator/real-file-check.js` (new) | Read-only checks for the real file, run in Chrome while the plugin is open |
| `read-money-spike.json`, `read-money-motion.json` (new) | The packs |

---

### Task 1: Automatic tests for what works today

**Files:** Create `figma-generator/test.mjs`, `figma-generator/tests/base.js`.

**Interfaces:**
- Produces: `node docs/design/figma-generator/test.mjs [file]`. Exit code 0 when all pass. In tests: `test(name: string, fn: () => Promise<void>)`, `equal(actual, expected)`, `runFile(json): Promise<Report>`, and `base(): Promise<Report>`, which replays the past scripts and builds `read-money-design.json`.

- [ ] **Step 1:** Commit the finished plugin fix first: `git add -- docs/design/figma-plugin/code.ts docs/superpowers && git commit -m "Stop the Figma plugin waiting forever, and design motion and tablet layouts"`
- [ ] **Step 2:** Write `tests/base.js`:

```js
test('the design file builds completely', async () => {
  const r = await base();
  equal(r.steps.filter(s => !s.ok), []);
  equal(r.screens, 118);
  equal(r.links, 636);
  equal(Object.keys(r.textDiffers), []);
});
```

- [ ] **Step 3:** Run `node docs/design/figma-generator/test.mjs`. Expected: fails, file not found.
- [ ] **Step 4:** Write `test.mjs`. Compile `code.ts` with `stripTypeScriptTypes`, write the page to the system temp folder, serve on a free port on 127.0.0.1, then run Chrome with `--headless=new --user-data-dir=<temp> --virtual-time-budget=90000 --dump-dom` and read the result from `<pre id="result">`. Use its own profile, never the user's.
- [ ] **Step 5:** Run again. Expected: `1 passed`, in under 30 seconds.
- [ ] **Step 6:** Commit.

### Task 2: Packs

**Files:** Create `figma-generator/pack-tools.js`, `tests/packs.js`. Modify `figma-plugin/code.ts`, `figma-stand-in.js`.

**Interfaces:**
- Produces, the pack format:

```ts
type Move = 'instant' | 'fade' | 'tab' | 'screen' | 'sheet' | 'leave' | 'change' | 'draw'
interface PackLink { from: string; path: string; name: string; on: 'click' | 'delay'; delay?: number; to: string | 'BACK'; move: Move; keep?: boolean }
interface VariantLink { component: string; from: string; to: string; on: 'click' | 'delay'; delay?: number; move: Move }
interface Pack { format: 'read-money-pack'; version: 1; pack: string; needs: string[]; edits: string[]
  components: PartSpec[]; sections: SectionSpec[]; links: PackLink[]; variantLinks: VariantLink[]
  flows: [string, string][]; expect: Record<string, string[]> }
```

- Produces, the moves:

| Move | Figma transition | Time |
|---|---|---|
| `instant` | none | 0 |
| `fade` | Dissolve, ease out | 150 ms |
| `tab`, `sheet`, `change` | Smart Animate, ease out | 250 ms |
| `leave` | Smart Animate, ease in | 200 ms |
| `screen` | Move in from the right, ease out | 300 ms |
| `draw` | Smart Animate, ease out | 400 ms |

- Produces, in the generator: `definePack(id: string, build: () => Promise<void>)`, `link2(link: PackLink)`, `serializePack(id: string): Pack`.
- `edits` are names of functions in `code.ts`. Each can be run again without harm.

- [ ] **Step 1:** Write the failing tests in `tests/packs.js`, using a small pack with one component, one section of two screens and three links:
  - `a pack adds only its own parts`: after base and pack, the IDs of the 118 base screens are unchanged and 2 screens are added.
  - `running a pack twice changes nothing`: same layer count and same link count after the second run.
  - `a pack without the base changes nothing`: on an empty file the report has a failed step whose error names the missing screen, and no layer was added.
  - `a missing layer is reported and skipped`: rename a target layer first; `report.missing` has 1 entry, `report.links` is 2.
  - `the base file is refused once a pack exists`: the error is "This file already has motion or tablet screens. Building the original design again would break their links."
  - `a tab linked to its own screen leaves no tap area`: no layer named "Tap area…" without a reaction.
  - `times match the design`: for each move, `reactions[0].actions[0].transition.duration` equals 0.15, 0.25, 0.2, 0.3 or 0.4 as in the table.
- [ ] **Step 2:** Run the tests. Expected: the seven new tests fail and the base test passes.
- [ ] **Step 3:** Add to the stand-in: `CHANGE_TO` only between variants of one set, `AFTER_TIMEOUT` needs a number of seconds, and setting a link to the layer's own screen stores no reaction, as real Figma does.
- [ ] **Step 4:** Add packs to `code.ts`. Check `needs` before any change. Mark every made layer with `setSharedPluginData('readmoney', 'pack', id)` and clear only layers with that id. Add the edit `remove-empty-tap-areas`.
- [ ] **Step 5:** Write `pack-tools.js`, reusing `serialize` from `build.mjs` for the layers.
- [ ] **Step 6:** Run all tests. Expected: `8 passed`.
- [ ] **Step 7:** Commit.

### Task 3: Small test in the real file

**Files:** Create `packs/spike.js`, `tests/spike.js`, `real-file-check.js`, `read-money-spike.json`.

**Interfaces:**
- Produces: the decision for tasks 4 to 7 and stage 2, written in the spec under section 8.

- [ ] **Step 1:** Draw section `9 Motion test` with three demonstrations, on copies so no existing component changes:
  - **Chart draws itself:** component `Test chart` with variants `Drawn=No` (bars 2 high, amounts in place) and `Drawn=Yes`. `No` changes to `Yes` after 1 ms with `draw`.
  - **Sheet rises:** screens `Test list`, `Test sheet, opening` and `Test sheet`. The opening screen has the scrim at 0% and the sheet below the edge. List to opening is `instant`, opening to sheet is after 1 ms with `sheet`, and closing uses `leave`.
  - **Tab pill slides:** component `Test navigation` with one `Selected pill` layer beside the four items. Two screens, linked with `tab`.
- [ ] **Step 2:** Test: `the motion test pack builds`: no failed step, and the sum of bar heights in `Drawn=Yes` matches `Month strip`.
- [ ] **Step 3:** Update the plugin in the Figma account. Compare the byte size of `code.ts` with the local file.
- [ ] **Step 4:** Ask the user to choose `read-money-spike.json` and press **Build the design**.
- [ ] **Step 5:** Play all three in Chrome. Take pictures during the movement. Pass means: bars grow from the line, the sheet rises while the scrim fades, the pill slides without content sliding about, and no amount is ever wrong.
- [ ] **Step 6: Decision.** If all pass, continue. If one fails, stop and offer the user its fallback: chart uses `fade`; sheet uses a Figma overlay that moves in from the bottom; pill uses `fade`.
- [ ] **Step 7:** Commit. The motion pack removes section 9.

### Task 4: Navigation motion

**Files:** Create `packs/motion.js`, `tests/motion.js`. Modify `code.ts` (edits `sliding-pill`, `sliding-switches`).

**Interfaces:**
- Consumes: `definePack`, `link2`, the moves, the Task 3 decision.
- Produces: pack `motion`, with existing links changed to the new moves.

- [ ] **Step 1:** Write the failing tests:
  - `every tab link slides`: all links from a navigation bar use `tab`.
  - `every sheet rises and leaves`: for Filter by category, bank, app and dates, Change category, Remember category and Reports choose dates, the way in passes through an opening screen and the scrim link uses `leave`.
  - `the dialog grows from 95%`: Delete everything has an opening screen with the dialog 95% as wide.
  - `payment details share the icon and amount`: both layers have the same name in the row and in the details, for Highway Fuels, Priya S. and NTB.
  - `switches and tabs slide`: `Period switch`, `Direction switch` and `Source tabs` each have one `Selected background` layer, and links between their screens use `change`.
  - `a category row opens smoothly`: links between Reports and `Reports, Groceries open` use `change`, and the row and its arrow have the same layer names in both.
  - `nothing on the 118 screens changed its text`: `textDiffers` is empty.
- [ ] **Step 2:** Run. Expected: the first six fail. The last one already passes and must keep passing.
- [ ] **Step 3:** Write `sliding-pill`: add one `Selected pill` layer to each version of `Navigation bar` and hide the pill inside the items. Size and colour stay the same. Write `sliding-switches` the same way for the three switches.
- [ ] **Step 4:** Build the opening screens in section `4.16 Motion states`, named `<screen>, opening`, from copies of the finished sheet screens.
- [ ] **Step 5:** Run all tests. Expected: pass.
- [ ] **Step 6:** Commit.

### Task 5: Loading components

**Files:** Modify `packs/motion.js`, `tests/motion.js`.

**Interfaces:**
- Produces: components `Loading icon` (Step 0 to 3, Motion full or reduced, Size 48 or 20), `Refresh line`, `Pull to refresh` (Pulling, Running, Done), `Button, loading`.

- [ ] **Step 1:** Write the failing tests:
  - `one loading cycle lasts 1.6 seconds`: the delays and moves of the four steps add up to 1.2 s plus a 0.4 s pause.
  - `the last line is marigold`: bound to `bg/attention`.
  - `reduced motion stands still`: no reactions, and all three lines drawn.
  - `a loading button keeps its size`: same width and height as `Button` with the original label.
  - `refresh ends in words`: Done versions say "Up to date" and "2 payments added".
- [ ] **Step 2:** Run. Expected: five failures.
- [ ] **Step 3:** Draw the components: a page outline with three ruled lines, each line a clipped bar whose width grows from 0.
- [ ] **Step 4:** Run. Expected: pass.
- [ ] **Step 5:** Commit.

### Task 6: Matching skeletons and opening the app

**Files:** Modify `packs/motion.js`, `tests/motion.js`, `code.ts` (edit `chart-skeleton-height`).

**Interfaces:**
- Consumes: `Loading icon`, `Loading`.
- Produces: screens `Opening`, `Transactions, loading`, `Payment, loading`, `Home, refreshing`, and repaired `Home, loading`, `Reports, loading` and `Accounts, loading`.

- [ ] **Step 1:** Write the failing tests:
  - `skeletons match the loaded screens`: for Home, Transactions, Reports, Accounts and payment details, each skeleton block has the same x, y, width and height as the part it stands for, within 1.
  - `the chart skeleton is 164 high`.
  - `a tap while loading works`: every navigation bar item on a loading screen has a click link, and no timer starts on a screen the user has left.
  - `content stays during a refresh`: `Home, refreshing` shows all texts of `Home`.
- [ ] **Step 2:** Run. Expected: four failures.
- [ ] **Step 3:** Draw them. Blocks fade between two tones, 1.2 seconds each way, with variant links.
- [ ] **Step 4:** Connect `Opening` to `Home, loading` to `Home`, and pull to refresh to `Home, refreshing` to `Home` with "Up to date".
- [ ] **Step 5:** Run. Expected: pass.
- [ ] **Step 6:** Commit.

### Task 7: Reduced motion and the guide

**Files:** Modify `packs/motion.js`, `tests/motion.js`.

**Interfaces:**
- Produces: section `5.3 Reduced motion`, guide `7 Motion`, and flows `17 Open the app`, `18 Reduced motion`.

- [ ] **Step 1:** Write the failing tests:
  - `the reduced journey only fades`: every link in section 5.3 uses `fade` or `instant`.
  - `the reduced journey is complete`: Home, Reports, a filter sheet and a payment can all be reached, and each has a way back.
  - `the guide states the real times`: the texts contain 150, 250, 200, 300 and 400 ms.
- [ ] **Step 2:** Run. Expected: three failures.
- [ ] **Step 3:** Copy the four screens, set loading parts to reduced, and link them.
- [ ] **Step 4:** Write the guide: rules, times, navigation table, loading table and reduced motion from spec sections 3 and 5. Add a Compose column:

| Motion | Compose |
|---|---|
| Screens and back | Navigation 3 `NavDisplay` transition and predictive back |
| Payment icon and amount | `SharedTransitionLayout` |
| Pill, segments, bars | `animateDpAsState` or `updateTransition` with `tween` |
| Sheets and dialogs | `ModalBottomSheet`, `Dialog` with `AnimatedVisibility` |
| Category rows | `AnimatedVisibility` with `expandVertically` |
| Loading icon and skeletons | `rememberInfiniteTransition` |
| Pull to refresh | `PullToRefreshBox` with a custom indicator |
| Reduced motion | System animation scale of 0 |

- [ ] **Step 5:** Run all tests. Expected: pass.
- [ ] **Step 6:** Commit.

### Task 8: Build and check in the real file

**Files:** Create `read-money-motion.json`. Modify both design documents and the project memory.

- [ ] **Step 1:** Update the plugin in the Figma account and compare sizes.
- [ ] **Step 2:** Ask the user to choose `read-money-motion.json` and press **Build the design**.
- [ ] **Step 3:** Run `real-file-check.js` in Chrome. Expected: no failed step, no broken link, no dead end in the prototypes, no empty tap area, the 118 base screen IDs unchanged, all texts equal to `expect`, and Home's navigation bar below its content.
- [ ] **Step 4:** Play in Chrome: opening the app, the four tabs, a payment and back, each sheet, the dialog, pull to refresh, and the reduced journey.
- [ ] **Step 5:** Fix anything found, with a test first, and repeat from step 1.
- [ ] **Step 6:** Record in the spec what was checked and what was not. Commit.
- [ ] **Step 7:** Write the stage 2 plan.
