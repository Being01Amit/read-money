let saved;
const start = async () => { await freshFile(); await runFile('read-money-motion.json'); await runFile('read-money-charts.json'); };
const pack = async () => { await start(); if (!saved) { saved = await serializePack('tablet'); await start(); } return saved; };
const sections = () => figma.root.children[2].children, screens = () => sections().flatMap(s => s.children), at = n => screens().find(f => f.name === n);
const own = () => sections().filter(s => /^(4\.(17|18|19|20)|5\.2) /.test(s.name)).flatMap(s => s.children);
const box = (n, f) => { const a = n.el.getBoundingClientRect(), b = f.el.getBoundingClientRect(); return { x: a.x - b.x, y: a.y - b.y, r: a.right - b.x, b: a.bottom - b.y }; };
const shown = (n, f) => { for (let c = n; c !== f; c = c.parent) if (c.visible === false) return false; return true; };

test('the tablet pack builds in full, twice', async () => {
  const p = await pack(), before = screens().length;
  for (const run of [1, 2]) {
    const r = await runFile(p);
    equal([run, r.steps.filter(s => !s.ok), r.missing, r.skipped, r.notes, r.textDiffers, r.tooWide], [run, [], [], 0, [], {}, []]);
    equal([r.links, r.variantLinks, screens().length - before], [p.links.length, p.variantLinks.length, 48]);
  }
  equal(Object.fromEntries(p.sections.filter(s => s.page === 'app').map(s => [s.name.split(' ')[0], s.frames.length])), { 4.17: 32, 4.18: 5, 4.19: 6, '4.20': 4, 5.2: 1 });
});
test('nothing is cut off at the sides', async () => {
  const p = await pack(); await runFile(p); const bad = [];
  for (const f of own()) for (const t of f.findAll(k => k.type === 'TEXT' && shown(k, f))) {
    let pane = t.parent; while (pane !== f && !pane.clipsContent) pane = pane.parent;
    const r = document.createRange(); r.selectNodeContents(t.el); const a = r.getBoundingClientRect(), b = pane.el.getBoundingClientRect(); if (a.width && (a.left < b.left - 1 || a.right > b.right + 1)) bad.push(f.name + ': ' + t.characters);
  }
  equal(bad, []);
});
test('bars keep their share of the track', async () => {
  const p = await pack(); await runFile(p); const bad = [], share = k => Math.round((1 - k.paddingRight / k.width) * 100);
  const tracks = f => f.findAll(k => /track$/i.test(k.name) && shown(k, f) && k.paddingRight != null && k.width > 0).map(k => { let i = k; while (i.parent && i.type !== 'INSTANCE') i = i.parent; return [i.name + '/' + k.name, share(k)]; });
  const want = new Map(); for (const n of ['Home', 'Reports', 'Reports, week', 'Reports, day', 'Reports, custom dates', 'Accounts', 'Accounts, week', 'Accounts, day', 'Accounts, custom', 'Accounts, apps', 'Accounts, apps, week', 'Accounts, apps, day', 'Accounts, apps, custom']) for (const [k, v] of tracks(at(n))) want.set(k, (want.get(k) || []).concat(v));
  for (const f of own()) for (const [k, v] of tracks(f)) if (!(want.get(k) || []).some(w => Math.abs(w - v) <= 1)) bad.push([f.name, k, v, want.get(k)]);
  equal(bad.slice(0, 12), []);
});
test('every amount is one the phone shows', async () => {
  const p = await pack(); await runFile(p); const amounts = f => f.findAll(k => k.type === 'TEXT' && shown(k, f)).flatMap(k => k.characters.match(/[₹][\d,]+/g) || []);
  const known = new Set(screens().filter(f => !own().includes(f)).flatMap(amounts)); equal(own().flatMap(f => amounts(f).filter(a => !known.has(a)).map(a => f.name + ' ' + a)), []);
});
test('every tablet screen can be reached and left', async () => {
  const p = await pack(), names = p.sections.filter(s => s.page === 'app').flatMap(s => s.frames.map(f => f.n)), next = {}; for (const l of p.links) (next[l.from] = next[l.from] || new Set()).add(l.to);
  const seen = new Set(), todo = p.flows.map(f => f[1]); while (todo.length) { const n = todo.pop(); if (seen.has(n)) continue; seen.add(n); (next[n] || []).forEach(q => todo.push(q)); }
  equal(names.filter(n => !seen.has(n)), []); equal(names.filter(n => !next[n]), []); equal([...seen].filter(n => !names.includes(n) && n !== 'BACK'), []);
});
test('the finished screens are left alone', async () => {
  const p = await pack(), look = f => JSON.stringify([f.name, f.x, f.y, f.width, f.height, f.findAll(k => k.type === 'TEXT').map(k => k.characters), f.findAll(k => (k.reactions || []).length).length]), before = new Map(screens().map(f => [f.id, look(f)]));
  await runFile(p); equal(screens().filter(f => before.has(f.id) && before.get(f.id) !== look(f)).map(f => f.name), []); equal(p.patches, []);
});
