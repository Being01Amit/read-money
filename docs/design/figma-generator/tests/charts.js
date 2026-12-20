let saved, boxes = {};
const start = async () => { await freshFile(); await runFile('read-money-motion.json'); };
const pack = async () => { await start(); if (!saved) { saved = await serializePack('charts'); boxes = Object.fromEntries(['Home', 'Reports, week', 'Accounts'].map(n => [n, saved.components.find(c => c.name === 'Draw, ' + n)])); await start(); } return saved; };
const sets = () => figma.root.children[1].findAllWithCriteria({ types: ['COMPONENT_SET'] });
const setOf = n => sets().find(c => c.name === n);
const screens = () => figma.root.children[2].children.flatMap(s => s.children);
const vis = (n, o) => { if (!n.visible) return o; if (n.type === 'TEXT') o.push(n.characters); (n.children || []).forEach(k => vis(k, o)); return o; };

test('the chart pack builds in full, twice', async () => {
  const p = await pack();
  for (const run of [1, 2]) {
    const r = await runFile(p);
    equal([run, r.steps.filter(s => !s.ok), r.missing, r.skipped, r.notes, r.textDiffers, r.tooWide], [run, [], [], 0, [], {}, []]);
    equal([r.links, r.variantLinks, r.patches], [p.links.length, p.variantLinks.length, p.patches.length]);
    equal(screens().length, 180);
  }
});
test('every bar in view is covered at first and free at the end', async () => {
  const p = await pack(); await runFile(p);
  for (const c of p.components.filter(q => /^Draw, /.test(q.name))) {
    const [no, yes] = setOf(c.name).children; equal([c.name, no.children.length > 0, no.children.length], [c.name, true, yes.children.length]);
    for (const h of no.children) { const k = h.children[0]; if (k.x || k.y || k.width < h.width || k.height < h.height || !h.clipsContent) equal([c.name, h.name], 'covered'); }
    for (const h of yes.children) { const k = h.children[0]; if (k.x < h.width && -k.y < h.height) equal([c.name, h.name], 'free'); }
  }
});
test('a cover never lies on an amount or a label', async () => {
  const p = await pack(); await runFile(p); const bad = [];
  for (const n of ['Home', 'Reports', 'Reports, week', 'Reports, day', 'Accounts', 'Accounts, apps', 'Category, Groceries']) {
    const area = screens().find(f => f.name === n).children.find(k => k.name.startsWith('Scroll area')), a = area.el.getBoundingClientRect();
    const texts = area.children[0].findAll(k => k.type === 'TEXT').map(k => { const r = document.createRange(); r.selectNodeContents(k.el); const b = r.getBoundingClientRect(), s = Math.min(k.fontSize, b.height); return { t: k.characters, x: b.x - a.x, y: b.y - a.y + (b.height - s) / 2, w: b.width, h: s }; }).filter(b => b.w && b.y < a.height);
    for (const h of setOf('Draw, ' + n).children[0].children) for (const b of texts) if (b.x < h.x + h.width - 1 && h.x < b.x + b.w - 1 && b.y < h.y + h.height - 1 && h.y < b.y + b.h - 1) bad.push(n + ': ' + h.name + ' on ' + b.t);
  }
  equal(bad, []);
});
test('the running total is true to the ledger', async () => {
  const p = await pack(); await runFile(p);
  const { now, was } = window.runningTotals; equal([now[14], was[14], was[29], now[11], was[11]], [30380, 29692, 39887, 26581, 27363]);
  const set = setOf('Running total'), words = set.children.map(v => v.findOne(k => k.name === 'Comparison').characters);
  equal(words, ['₹30,380 by 15 December, ₹688 more than by 15 November', '₹30,380 by 15 December, ₹688 more than by 15 November', '₹26,581 by 12 December, ₹782 less than by 12 November']);
  // Heights on one scale: the last step of each month against its amount
  const level = (g, d) => { const k = set.children[1].findOne(q => q.name === g && q.children && q.children.length > 5).children.find(q => q.name === 'Day ' + d); return 130 - (k.y + k.height / 2); };
  const want = v => v / 40000 * 110; for (const [g, d, v] of [['December', 15, 30380], ['December', 1, 12652], ['November', 15, 29692], ['November', 30, 39887]]) equal([g, d, Math.abs(level(g, d) - want(v)) < 0.2], [g, d, true]);
  for (const [n, s] of [['Reports', 'State=Drawn'], ['Reports, drawing', 'State=Start'], ['Reports, 12 December chosen', 'State=12 December'], ['Reports, Groceries open', 'State=Drawn']]) { const c = screens().find(f => f.name === n).children.find(k => k.name.startsWith('Scroll area')).children[0].children.map(k => k.name); equal([n, c.indexOf('Running total'), c.lastIndexOf('Money in and out')], [n, c.lastIndexOf('Money in and out') + 1, c.lastIndexOf('Money in and out')]); }
});
test('only the three month reports gained text', async () => {
  const p = await pack(), before = new Map(screens().map(f => [f.id, vis(f, []).join('|')])); await runFile(p);
  const changed = screens().filter(f => before.has(f.id) && before.get(f.id) !== vis(f, []).join('|')).map(f => f.name).sort();
  equal(changed, ['Reports', 'Reports, 12 December chosen', 'Reports, Groceries open']); equal([...before.keys()].filter(id => !screens().some(f => f.id === id)), []);
});
test('the finished screens stay complete, and drawing leads back to them', async () => {
  const p = await pack(); await runFile(p); const own = p.components.filter(c => /^Draw, /.test(c.name)).map(c => c.name.replace('Draw, ', ''));
  equal(screens().filter(f => own.includes(f.name) && f.findAll(k => /^Draw, /.test(k.name)).length).map(f => f.name), []);
  equal(own.filter(n => !p.links.some(l => l.from === n + ', drawing' && l.on === 'delay' && l.to === n)), []);
  equal(own.filter(n => !p.links.some(l => l.to === n + ', drawing')), []);
  const timed = screens().flatMap(f => f.reactions || []).filter(r => r.trigger.type === 'AFTER_TIMEOUT').map(r => r.actions[0].navigation); equal([...new Set(timed)], ['SWAP']);
});
test('every tap works while a chart is being drawn', async () => {
  const p = await pack(); await runFile(p); const at = n => screens().find(f => f.name === n), count = f => f.findAll(k => (k.reactions || []).length > 0).length, bad = [];
  for (const c of p.components.filter(q => /^Draw, /.test(q.name))) { const n = c.name.replace('Draw, ', ''), a = count(at(n)), b = count(at(n + ', drawing')); const own = n === 'Accounts' || n === 'Accounts, apps' ? 1 : 0; if (b < a - own) bad.push([n, a, b]); }
  equal(bad, []);
});
test('choosing a part fades the others and can be undone', async () => {
  const p = await pack(); await runFile(p);
  for (const [n, from, part] of [['Accounts, HDFC Bank chosen', 'Accounts', 'HDFC Bank'], ['Accounts, apps, Samsung Pay chosen', 'Accounts, apps', 'Samsung Pay']]) {
    const f = screens().find(q => q.name === n), faded = f.findAll(k => /^Faded, /.test(k.name)).map(k => k.name); equal([n, faded.length, faded.includes('Faded, ' + part), f.findAll(k => k.name === 'Chosen row').length], [n, 4, false, 1]);
    equal(p.links.filter(l => l.name === part && [from, n].includes(l.from) && !/drawing$/.test(l.to)).map(l => [l.from, l.to]), [[from, n], [n, from]]);
  }
});
