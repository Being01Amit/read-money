// ---------------------------------------------------------------- 9. Running it
async function openFile() {
  const pages = figma.root.children; if (pages.length < 3) throw new Error('This is not the Read Money design file. Open “Read Money – App Design” and run the plugin there.');
  pgDocs = pages[0]; pgLib = pages[1]; pgApp = pages[2]; for (const p of [pgDocs, pgLib, pgApp]) await p.loadAsync(); await figma.setCurrentPageAsync(pgApp);
  const cols = await figma.variables.getLocalVariableCollectionsAsync(), dark = cols.find(c => c.name === 'Color Dark'); if (!dark) throw new Error('The colour sets are missing. Open “Read Money – App Design” and run the plugin there.');
  V = {}; VD = {}; VID = {}; for (const v of await figma.variables.getLocalVariablesAsync()) { VID[v.id] = v; if (v.variableCollectionId === dark.id) VD[v.name] = v; else V[v.name] = v; }
  S = {}; for (const s of await figma.getLocalTextStylesAsync()) S[s.name] = s; E = {}; for (const s of await figma.getLocalEffectStylesAsync()) E[s.name] = s;
  C = {}; for (const c of pgLib.findAllWithCriteria({ types: ['COMPONENT', 'COMPONENT_SET'] })) if (c.parent.type !== 'COMPONENT_SET') C[c.name] = c;
  for (const n of ['Button', 'Transaction row', 'Source row', 'Month strip', 'Navigation bar']) if (!C[n]) throw new Error('The component “' + n + '” is missing from page 3.');
  if (!pgApp.children.some(n => n.name === '4.2 Transactions')) throw new Error('The Transactions section is missing from the screens page.');
  await Promise.all([[AN, 'SemiBold'], [AN, 'Medium'], [AN, 'Regular'], [NO, 'SemiBold'], [NO, 'Medium']].map(f => figma.loadFontAsync({ family: f[0], style: f[1] })));
}
async function clearOwn() { for (const p of [pgDocs, pgApp]) for (const s of p.children.slice()) if (s.type === 'SECTION' && s.getSharedPluginData(NS, MARK)) s.remove(); for (const k in SC) delete SC[k]; for (const s of pgApp.children) if (s.type === 'SECTION' && s.name === '4.1 Home') for (const f of s.children) SC[f.name] = f; if (!SC.Home) throw new Error('The Home screen is missing from the screens page.'); }
async function repairColours() { // icons that were drawn black instead of ink
  let n = 0; for (const s of pgApp.children) { if (s.type !== 'SECTION') continue; for (const r of s.findAllWithCriteria({ types: ['INSTANCE'] })) { if (r.name !== 'Category icon') continue; const row = r.parent, money = row.findOne(q => q.name === 'Amount'), g = r.findOne(q => q.name === 'Glyph'); if (!g) continue; const a = money && money.type === 'TEXT' ? money.characters : '', moved = row.findOne(q => q.name === 'Detail' && q.type === 'TEXT' && /Not spending/.test(q.characters)); g.fills = P(moved ? 'text/secondary' : /^\+/.test(a) ? 'text/in' : 'text/ink'); n++; } }
  const m = fixGlyphs();
  report.notes.push('Category icons given their ink colour: ' + n + '. Other black icons repaired: ' + m);
}
function fixGlyphs() { let m = 0; for (const s of pgApp.children) if (s.type === 'SECTION') for (const g of s.findAllWithCriteria({ types: ['VECTOR'] })) { if (g.name !== 'Glyph' || !Array.isArray(g.fills) || !g.fills.length) continue; const q = g.fills[0]; if (q.type !== 'SOLID' || q.color.r + q.color.g + q.color.b > 0) continue; const b = q.boundVariables && q.boundVariables.color; g.fills = b && VID[b.id] ? [paintOf(VID[b.id])] : P('text/ink'); m++; }
  return m;
}
const STEPS = [
  ['Check the file and load fonts', openFile],
  ['Remove what an earlier run made', clearOwn],
  ['Add and repair components', buildComponents],
  ['Transactions: missing results', buildTransactions],
  ['Payment details', buildDetails],
  ['Add and edit', buildAdd],
  ['Review', buildReview],
  ['Reports', buildReports],
  ['Categories', buildCategories],
  ['Accounts', buildAccounts],
  ['Setup, settings and data', buildSettings],
  ['Repair icon colours', repairColours]
].concat(typeof LATER === 'undefined' ? [] : LATER);
let busy = false;
async function run() {
  if (busy) return; busy = true; report.steps = []; report.notes = []; report.missingLinks = []; report.hotspots = 0; report.links = 0;
  try { if (figma.saveVersionHistoryAsync) await figma.saveVersionHistoryAsync('Before the Read Money plugin'); } catch (e) { report.notes.push('No version was saved first: ' + e.message); }
  say('steps', { names: STEPS.map(s => s[0]) });
  for (let i = 0; i < STEPS.length; i++) {
    say('step', { i, state: 'run' }); waiting = [];
    try { if (i) await figma.setCurrentPageAsync(pgApp); await STEPS[i][1](); await settle(); report.steps.push({ name: STEPS[i][0], ok: true }); say('step', { i, state: 'ok' }); }
    catch (e) { const text = (e && e.message) || String(e); report.steps.push({ name: STEPS[i][0], ok: false, error: text, where: String((e && e.stack) || '').split('\n').slice(0, 4).join(' | ') }); say('step', { i, state: 'fail', text }); if (i === 0) break; }
  }
  busy = false; const bad = report.steps.filter(s => !s.ok).length; say('done', { failed: bad, report });
}
figma.showUI(__html__, { width: 380, height: 560 });
figma.ui.onmessage = async m => { if (m.type === 'start') await run(); if (m.type === 'save' && typeof exportAll !== 'undefined') await exportAll(); if (m.type === 'close') figma.closePlugin(); };
