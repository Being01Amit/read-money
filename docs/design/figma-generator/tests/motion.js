let saved;
const pack = async () => { await freshFile(); if (!saved) { saved = await serializePack('motion'); await freshFile(); } return saved; };
const design = async () => (await fetch('/read-money-design.json')).json();
const sets = () => figma.root.children[1].findAllWithCriteria({ types: ['COMPONENT_SET'] });
const setOf = n => sets().find(c => c.name === n);
const screens = () => figma.root.children[2].children.flatMap(s => s.children);

test('the motion pack builds in full, twice', async () => {
  const p = await pack();
  for (const run of [1, 2]) {
    const r = await runFile(p);
    equal([run, r.steps.filter(s => !s.ok), r.missing, r.skipped, r.notes.filter(n => !/Empty tap/.test(n)), r.textDiffers, r.tooWide], [run, [], [], 0, [], {}, []]);
    equal([r.links, r.selfLinks, r.variantLinks, r.patches], [p.links.length, 0, p.variantLinks.length, p.patches.length]);
  }
});
test('nothing on the finished screens changed its text', async () => {
  const p = await pack(); await runFile(p);
  const want = (await design()).expect, vis = (n, o) => { if (!n.visible) return o; if (n.type === 'TEXT') o.push(n.characters); (n.children || []).forEach(k => vis(k, o)); return o; };
  // The three loading screens have a new skeleton, so their old headings are hidden on purpose
  const bad = screens().filter(f => want[f.name] && !/^(Home|Reports|Accounts), loading$/.test(f.name) && [...new Set(vis(f, []))].sort().join('|') !== want[f.name].slice().sort().join('|')).map(f => f.name);
  equal(bad, []);
});
test('every tab link slides', async () => {
  const p = await pack(); await runFile(p); const bad = []; let n = 0;
  for (const f of screens()) {
    const bar = f.children.find(k => k.name === 'Navigation bar'); if (!bar || /^Reduced/.test(f.name)) continue;
    for (const t of bar.children[0].children) for (const q of t.reactions || []) { n++; const a = q.actions[0]; if (a.transition.type !== 'SMART_ANIMATE' || a.transition.duration !== 0.25) bad.push(f.name + ' > ' + t.name); }
  }
  equal(bad, []); equal(n >= 140, true);
});
test('every sheet rises and leaves', async () => {
  const p = await pack();
  for (const n of ['Filter by category', 'Filter by bank', 'Filter by app', 'Filter by dates', 'Change category', 'Reports, choose dates']) {
    equal([n, p.links.filter(l => l.to === n && l.move === 'sheet').map(l => [l.from, l.delay])], [n, [[n + ', opening', 1]]]);
    equal([n, p.links.filter(l => l.from === n && l.name === 'Scrim').map(l => l.move)], [n, ['leave']]);
  }
  const frames = p.sections.find(s => s.name === '4.16 Motion states').frames;
  equal(frames.filter(f => !f.k.some(k => k.n === 'Scrim' && k.op === 0)).map(f => f.n), []);
});
test('one marker slides in each switch', async () => {
  const p = await pack(); await runFile(p);
  for (const [set, name, count] of [['Navigation bar', 'Selected pill', 4], ['Period switch', 'Selected background', 4], ['Direction switch', 'Selected background', 3], ['Type switch', 'Selected background', 4], ['Source tabs', 'Selected line', 2]]) {
    const marks = setOf(set).children.map(v => v.findAll(k => k.name === name));
    equal([set, marks.map(m => m.length), new Set(marks.map(m => m[0].x)).size], [set, Array(count).fill(1), count]);
  }
});
test('loading keeps its size and its time', async () => {
  const p = await pack(), cycle = p.variantLinks.filter(v => v.component === 'Loading icon, 48'), time = { draw: 400, fade: 150 };
  equal(cycle.reduce((a, v) => a + time[v.move] + (v.delay > 1 ? v.delay : 0), 0), 1600);
  equal(p.variantLinks.filter(v => /still/i.test(v.component + v.from)), []);
  await runFile(p);
  equal(setOf('Button, loading').children.map(v => [v.width, v.height]), [[352, 48], [352, 48]]);
  const last = setOf('Loading icon, 48').children[3].children.find(k => k.name === 'Line 3').children[0];
  equal(MOCK.vars.get(last.fills[0].boundVariables.color.id).name, 'bg/attention');
});
test('skeletons match the loaded screens', async () => {
  const p = await pack(); await runFile(p);
  for (const n of ['Home', 'Transactions', 'Reports', 'Accounts', 'Payment, Priya S.']) {
    const area = screens().find(f => f.name === n).children.find(k => k.name.startsWith('Scroll area')), v = setOf('Skeleton, ' + n.split(',')[0]).children[0], a = area.absoluteBoundingBox;
    equal([n, Math.round(v.height), v.children.length >= 15], [n, Math.round(area.height), true]);
    const bars = area.findAll(k => k.type === 'INSTANCE' && /^Day \d+$/.test(k.name)).map(k => k.absoluteBoundingBox).filter(b => b.y - a.y < area.height).map(b => [Math.round(b.x - a.x), Math.round(b.y - a.y), Math.round(b.height)].join());
    const have = new Set(v.children.map(k => [Math.round(k.x), Math.round(k.y), Math.round(k.height)].join()));
    equal([n, bars.filter(q => !have.has(q))], [n, []]);
  }
  for (const n of ['Home', 'Reports', 'Accounts']) {
    const area = screens().find(f => f.name === n + ', loading').children.find(k => k.name.startsWith('Scroll area'));
    equal([n, area.children.map(k => [k.name, k.visible])], [n, [['Content', false], ['Skeleton', true]]]);
  }
});
test('a tap while loading works, and content stays during a refresh', async () => {
  const p = await pack();
  for (const n of ['Transactions, loading', 'Home, pulling', 'Home, refreshing', 'Reports, refreshing']) equal([n, p.links.filter(l => l.from === n && l.on === 'click').length], [n, 4]);
  const { expect } = await design(); equal(expect.Home.filter(t => !p.expect['Home, refreshing'].includes(t)), []);
});
test('the reduced journey only fades and is complete', async () => {
  const p = await pack(), own = p.links.filter(l => /^Reduced/.test(l.from)), seen = new Set(), todo = ['Reduced, opening'];
  equal([...new Set(own.map(l => l.move))], ['fade']);
  while (todo.length) { const n = todo.pop(); if (seen.has(n)) continue; seen.add(n); own.filter(l => l.from === n && l.to !== 'BACK').forEach(l => todo.push(l.to)); }
  equal([...seen].sort(), p.sections.find(s => s.name === '5.3 Reduced motion').frames.map(f => f.n).sort());
  const guide = JSON.stringify(p.sections.find(s => s.name === '7 Motion')); equal(['150 ms', '250 ms', '200 ms', '300 ms', '400 ms'].filter(t => !guide.includes(t)), []);
});
