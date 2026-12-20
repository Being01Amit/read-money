// A small pack: one component, one section of two screens, and three links.
definePack('small', async () => {
  const set = (name, kids) => F(name, 'H', { comp: 1, bg: 'bg/surface', p: [8], w: 120, h: 48 }, kids);
  const sec = figma.createSection(); sec.name = 'Small components'; pgLib.appendChild(sec);
  asSet([set('On=No', [T('Off', 'Body/Large')]), set('On=Yes', [T('On', 'Body/Large')])], 'Small switch', 'Only for the tests.', 2, 40, 64, sec);
  section(pgApp, '9 Small pack', [
    F('Small one', 'V', { bg: 'bg/page', w: 384, h: 832 }, [inst('Status bar'), inst('Small switch', 'On=No'), btn('Primary', 'Next')]),
    F('Small two', 'V', { bg: 'bg/page', w: 1280, h: 800 }, [T('The end', 'Title/Screen'), btn('Primary', 'Again')])
  ], 2);
  link2({ from: 'Home', name: 'Month strip', on: 'click', to: 'Small one', move: 'screen' });
  link2({ from: 'Small one', name: 'Next', on: 'click', to: 'Small two', move: 'tab' });
  link2({ from: 'Small two', name: 'Again', on: 'click', to: 'Home', move: 'fade' });
});

const pages = () => figma.root.children;
const onPages = fn => pages().flatMap(p => p.findAll(fn || (() => true)));
const screens = () => pages()[2].findAll(n => n.parent.type === 'SECTION');
const links = () => onPages(n => n.reactions.length);
const ids = list => list.map(n => n.id);
const failed = r => r.steps.filter(s => !s.ok);
const go = (layer, i = 0) => layer.reactions[i].actions[0];
const inScreen = (screen, name) => frameOf(2, screen).findOne(n => n.name === name);
const bare = more => ({ format: 'read-money-pack', version: 1, pack: 'bare', needs: [], edits: [], components: [], sections: [], links: [], variantLinks: [], flows: [], expect: {}, ...more });
// The same link, but saying exactly which layer it starts from, as pack files do
const at = (layer, link) => { let f = layer; while (f.parent.type !== 'SECTION') f = f.parent; return { ...link, from: f.name, path: MOCK.pathIn(f, layer).join('.'), name: layer.name }; };
const click = (from, name, to, move = 'fade', more = {}) => ({ from, path: '', name, on: 'click', to, move, ...more });
// What a run leaves behind, without the IDs, which are new for parts that are drawn again
const picture = () => {
  const nameOf = id => { const n = id && MOCK.byId.get(id); return n ? n.name + (n.removed ? ' (removed)' : '') : id; };
  return pages().map(p => [p.flowStartingPoints.map(f => [f.name, nameOf(f.nodeId)]), p.findAll(() => true).map(n => [n.type, n.name, n.x, n.y, n.getSharedPluginData('readmoney', 'pack'), n.reactions.map(r => [r.trigger, { ...r.actions[0], destinationId: nameOf(r.actions[0].destinationId) }])])]);
};
// Name, place, size and links of every layer, by ID
const facts = () => new Map(onPages().map(n => { const b = n.absoluteBoundingBox; return [n.id, [n.name, n.parent.id, b.x, b.y, b.width, b.height].join('|') + '|' + JSON.stringify(n.reactions)]; }));
const overlap = (a, b) => a !== b && a.x < b.x + b.width && b.x < a.x + a.width && a.y < b.y + b.height && b.y < a.y + a.height;
const isPack = n => n.getSharedPluginData('readmoney', 'pack') !== '';
let saved;
// The small pack, drawn once in a finished file that is then thrown away
const small = async () => { if (!saved) { await freshFile(); saved = await serializePack('small'); } return saved; };
const withSmall = async () => { const pack = await small(); await freshFile(); return pack; };

test('a pack adds only its own parts', async () => {
  const pack = await withSmall(), before = screens(), all = ids(onPages()), was = facts();
  equal(before.length, 118);
  const r = await runFile(pack);
  equal(failed(r), []);
  equal([r.links, r.missing, r.textDiffers, r.screens], [3, [], {}, 120]);
  equal(ids(screens()).filter(id => ids(before).includes(id)), ids(before));
  equal(screens().length, 120);
  // Every layer that was there is still there with the same name, place, size and links, apart from the one link this pack sets
  const now = facts();
  equal(all.filter(id => now.get(id) !== was.get(id)).map(id => MOCK.byId.get(id).name), ['Month strip']);
  const plain = s => s.slice(0, s.indexOf('|['));
  equal(all.filter(id => plain(now.get(id) || '|[') !== plain(was.get(id))), []);
  equal(frameOf(2, 'Small two').width, 1280);
  // Every layer it made carries its mark, apart from the layers inside an instance
  const old = new Set(all), inside = n => n.parent && (n.parent.type === 'INSTANCE' || inside(n.parent));
  equal(onPages(n => !old.has(n.id) && !inside(n) && n.getSharedPluginData('readmoney', 'pack') !== 'small').map(n => n.name), []);
});

test('running a pack twice changes nothing', async () => {
  // Layers inside an instance that refuse a link get a tap area, which must not pile up either
  const drawn = await withSmall();
  const pack = { ...drawn, links: [...drawn.links, click('Home', 'Reports', 'Small two', 'tab')], flows: [['Small journey', 'Small one']] };
  MOCK.blockInstanceReactions = true;
  const first = await runFile(pack), layers = onPages().length, linked = links().length, look = picture();
  const second = await runFile(pack);
  equal(failed(second), []);
  equal([onPages().length, links().length, second.links], [layers, linked, first.links]);
  equal(JSON.stringify(picture()) === JSON.stringify(look), true);
});

test('a pack without the base changes nothing', async () => {
  const pack = await small();
  await emptyFile();
  const r = await runFile(pack);
  equal(failed(r).length, 1);
  for (const n of ['Home', 'Status bar', 'Button']) equal([n, failed(r)[0].error.includes(n)], [n, true]);
  equal(onPages().length, 0);
  // A finished file that lacks one screen and one component is left alone too
  await freshFile();
  const look = JSON.stringify(picture());
  const r2 = await runFile({ ...pack, needs: [...pack.needs, 'No such screen', 'No such part'], edits: ['remove-empty-tap-areas'] });
  equal(failed(r2).length, 1);
  equal(/No such screen.*No such part/.test(failed(r2)[0].error), true);
  equal(JSON.stringify(picture()) === look, true);
});

test('a missing layer is reported and skipped', async () => {
  const pack = await withSmall();
  inScreen('Home', 'Month strip').name = 'Renamed by hand';
  const r = await runFile(pack);
  equal(failed(r), []);
  equal(r.missing.length, 1);
  equal(r.missing[0].includes('Home > Month strip'), true);
  equal(r.links, 2);
});

test('the base file is refused once a pack exists', async () => {
  const pack = await withSmall();
  await runFile(pack);
  const look = JSON.stringify(picture()), before = ids(onPages());
  const r = await runFile('read-money-design.json');
  equal(failed(r).map(s => s.error), ['This file already has motion or tablet screens. Building the original design again would break their links.']);
  equal(JSON.stringify(picture()) === look, true);
  equal(ids(onPages()).join() === before.join(), true);
});

test('a tab linked to its own screen leaves no tap area', async () => {
  const r = await base();
  equal(onPages(n => n.name.startsWith('Tap area') && !n.reactions.length).map(n => n.name), []);
  equal(r.selfLinks, 7);
});

test('times match the design', async () => {
  await freshFile();
  const moves = { instant: null, fade: ['DISSOLVE', 'EASE_OUT', 0.15], tab: ['SMART_ANIMATE', 'EASE_OUT', 0.25], sheet: ['SMART_ANIMATE', 'EASE_OUT', 0.25], change: ['SMART_ANIMATE', 'EASE_OUT', 0.25], leave: ['SMART_ANIMATE', 'EASE_IN', 0.2], screen: ['MOVE_IN', 'EASE_OUT', 0.3], draw: ['SMART_ANIMATE', 'EASE_OUT', 0.4] };
  for (const move in moves) {
    const r = await runFile(bare({ links: [click('Home', 'Month strip', 'Reports', move)] }));
    equal([move, r.links], [move, 1]);
    const t = go(inScreen('Home', 'Month strip')).transition;
    equal([move, t && [t.type, t.easing.type, t.duration]], [move, moves[move]]);
    if (move === 'screen') equal(t.direction, 'LEFT');
  }
});

test('a delay is passed in seconds, down to 1 ms', async () => {
  const pack = await withSmall();
  const r = await runFile({ ...pack,
    links: [{ from: 'Small one', path: '', name: 'Small one', on: 'delay', delay: 1, to: 'Small two', move: 'draw' }, click('Small two', 'Again', 'BACK')],
    variantLinks: [{ component: 'Small switch', from: 'On=No', to: 'On=Yes', on: 'delay', delay: 1200, move: 'change' }, { component: 'Small switch', from: 'On=Yes', to: 'On=Gone', on: 'click', move: 'change' }] });
  equal([failed(r), r.links, r.variantLinks, r.missing.length], [[], 2, 1, 1]);
  equal(frameOf(2, 'Small one').reactions[0].trigger, { type: 'AFTER_TIMEOUT', timeout: 0.001 });
  equal(go(inScreen('Small two', 'Again')), { type: 'BACK' });
  const [no, yes] = pages()[1].findOne(n => n.name === 'Small switch').children;
  equal([no.reactions[0].trigger, go(no).navigation, go(no).destinationId === yes.id], [{ type: 'AFTER_TIMEOUT', timeout: 1.2 }, 'CHANGE_TO', true]);
});

test('a pack leaves other packs and moved base screens alone', async () => {
  const pack = await withSmall();
  await runFile(pack);
  // The second pack adds a screen to the first one's section, and a base screen is dragged there by hand
  const extra = { page: 'app', name: '9 Small pack', extra: 1, cols: 1, frames: [{ t: 'F', n: 'Other screen', l: 'V', sh: 'FIXED', sv: 'FIXED', w: 640, h: 400, f: 'L:bg/page' }] };
  const other = bare({ pack: 'other', sections: [extra], flows: [['Other journey', 'Other screen']] });
  equal(failed(await runFile(other)), []);
  const moved = frameOf(2, 'Settings');
  frameOf(2, 'Small one').parent.appendChild(moved);
  const keep = [frameOf(2, 'Other screen').id, moved.id], flows = pages()[2].flowStartingPoints.length;
  equal(failed(await runFile(pack)), []);
  equal([frameOf(2, 'Other screen').id, frameOf(2, 'Settings').id], keep);
  equal(pages()[2].children.filter(s => s.name === '9 Small pack').length, 1);
  equal(screens().length, 121);
  equal(pages()[2].flowStartingPoints.length, flows);
  // Nothing in the shared section lies on top of something else
  const k = frameOf(2, 'Other screen').parent.children;
  equal(k.filter(a => k.some(b => overlap(a, b))).map(n => n.name), []);
});

test('only empty tap areas are removed', async () => {
  await freshFile();
  const home = frameOf(2, 'Home');
  const area = (name, more) => { const f = figma.createFrame(); f.name = name; f.fills = []; home.appendChild(f); f.layoutPositioning = 'ABSOLUTE'; if (more) more(f); return f; };
  await figma.setCurrentPageAsync(pages()[2]);
  const empty = area('Tap area, unused');
  const kept = [area('Something else'), area('Tap area, filled', f => { f.fills = [{ type: 'SOLID', color: { r: 1, g: 0, b: 0 } }]; }), area('Tap area, with a child', f => f.appendChild(figma.createRectangle()))];
  const linked = area('Tap area, linked');
  await linked.setReactionsAsync([{ trigger: { type: 'ON_CLICK' }, actions: [{ type: 'BACK' }] }]);
  const r = await runFile(bare({ edits: ['remove-empty-tap-areas'] }));
  equal(failed(r), []);
  equal([empty.removed, ...kept.map(n => n.removed), linked.removed], [true, false, false, false, false]);
  // An edit this plugin does not have is refused before anything changes
  equal(failed(await runFile(bare({ edits: ['no-such-edit'] }))).map(s => s.name), ['Check the file and load fonts']);
});

test('a pack link replaces the link a layer had', async () => {
  const pack = await withSmall();
  const areas = () => onPages(n => n.name === 'Tap area, Accounts' && n.parent.name === 'Home').length;
  MOCK.blockInstanceReactions = true;
  const links = [click('Home', 'Accounts', 'Small one', 'tab')];
  await runFile({ ...pack, links });
  equal(areas(), 1);
  await runFile({ ...pack, links });
  equal(areas(), 1);
  equal(go(frameOf(2, 'Home').findOne(n => n.name === 'Tap area, Accounts')).destinationId, frameOf(2, 'Small one').id);
});

test('the plugin says which file it was given', async () => {
  const pack = await withSmall();
  const loaded = async design => { let m; MOCK.onui = x => { if (x.type === 'loaded') m = x; }; await MOCK.figma.ui.onmessage({ type: 'design', design }); return [m.ok, m.kind, m.pack]; };
  equal(await loaded(await (await fetch('/read-money-design.json')).json()), [true, 'design', '']);
  equal(await loaded(pack), [true, 'pack', 'small']);
  for (const wrong of [null, {}, [], { ...pack, version: 2 }, { ...pack, pack: '' }, { ...pack, links: undefined }]) equal(await loaded(wrong), [false, '', '']);
});

test('a name shared by several layers is reported, not guessed', async () => {
  await freshFile();
  const areas = () => onPages(n => n.name.startsWith('Tap area')), before = areas().length;
  const reports = frameOf(2, 'Reports'), tab = reports.findOne(n => n.name === 'Navigation bar').findOne(n => n.name === 'Home');
  const link = at(tab, click('', '', 'Accounts'));
  tab.name = 'Renamed by hand';
  const others = reports.findAll(n => n.name === 'Home').map(n => [n, JSON.stringify(n.reactions)]);
  // One other visible layer is called Home: a category. It is the only match left, and still the wrong one
  equal(others.length > 0, true);
  const r = await runFile(bare({ links: [link, click('Reports', 'Rule line', 'Accounts')] }));
  equal([r.links, r.missing.length, areas().length], [0, 2, before]);
  equal(/^Reports > Home: the layer is not where it was, and another layer may/.test(r.missing[0]), true);
  equal(/^Reports > Rule line: .* \d+ visible layers have this name$/.test(r.missing[1]), true);
  equal(others.filter(([n, was]) => JSON.stringify(n.reactions) !== was).length, 0);
  // A layer that was moved is still found when nothing else has its name
  const strip = inScreen('Home', 'Month strip'), moved = at(strip, click('', '', 'Accounts', 'fade', { unique: true }));
  strip.parent.insertChild(0, strip);
  const r2 = await runFile(bare({ links: [moved] }));
  equal([r2.links, r2.missing, go(strip).destinationId], [1, [], frameOf(2, 'Accounts').id]);
});

test('what a failed run left is cleared by the next one', async () => {
  const pack = await withSmall(), base = new Set(ids(onPages()));
  equal(failed(await runFile(pack)), []);
  const count = onPages().length, look = JSON.stringify(picture());
  const spoil = change => { const p = structuredClone(pack); change(p); return p; };
  const badPart = spoil(p => { p.components[0].set[1].k[0].st = 'No such style'; });
  const badScreen = spoil(p => { p.sections[0].frames[1].k[0].st = 'No such style'; });
  for (const p of [badPart, badScreen]) equal(failed(await runFile(p)).some(s => /No such style/.test(s.error)), true);
  // Everything the failed runs made can be found again, so nothing is left without a mark
  const inside = n => n.parent && (n.parent.type === 'INSTANCE' || inside(n.parent));
  equal(onPages(n => !base.has(n.id) && !inside(n) && !isPack(n)).map(n => n.type + ' ' + n.name), []);
  equal(failed(await runFile(pack)), []);
  equal(onPages().length, count);
  equal(JSON.stringify(picture()) === look, true);
});

test('layers grouped by hand do not stop the clearing', async () => {
  const pack = await withSmall();
  await runFile(pack);
  const count = onPages().length, one = frameOf(2, 'Small one');
  await figma.setCurrentPageAsync(pages()[2]);
  const group = figma.createFrame(); group.name = 'Grouped by hand'; one.appendChild(group);
  group.appendChild(inScreen('Small one', 'Next'));
  equal(failed(await runFile(pack)), []);
  equal([onPages().length, screens().length], [count, 120]);
});

test('layers placed on a finished screen by hand are kept', async () => {
  const pack = await withSmall();
  await runFile(pack);
  const home = frameOf(2, 'Home');
  const placed = pages()[1].findOne(n => n.name === 'Small switch').children[0].createInstance();
  home.appendChild(placed);
  const copied = inScreen('Small one', 'Next').clone();
  home.appendChild(copied);
  equal([isPack(placed), isPack(copied)], [true, true]);
  equal(failed(await runFile(pack)), []);
  equal([placed.removed, copied.removed, screens().length], [false, false, 120]);
  equal(failed(await runFile('read-money-design.json')).map(s => /already has motion/.test(s.error)), [true]);
});

test('a link that Figma did not store is reported', async () => {
  const pack = await withSmall();
  await runFile({ ...pack, variantLinks: [{ component: 'Small switch', from: 'On=No', to: 'On=Yes', on: 'click', move: 'change' }] });
  // Same destinations as the links that are there, with another move
  const strip = inScreen('Home', 'Month strip'), areas = () => onPages(n => n.name.startsWith('Tap area')).length, before = areas();
  const again = move => bare({ links: [at(strip, click('', '', 'Small one', move))], variantLinks: [{ component: 'Small switch', from: 'On=No', to: 'On=Yes', on: 'click', move }] });
  MOCK.storeReactions = (now, old) => old;
  let r = await runFile(again('draw'));
  equal([r.links, r.variantLinks, r.missing.length, r.tapAreas, areas()], [0, 0, 2, 0, before]);
  // Numbers that come back slightly rounded are fine, and so is no transition at all for instant
  const round = fn => now => now.map(x => ({ trigger: { ...x.trigger, ...(x.trigger.timeout === undefined ? {} : { timeout: fn(x.trigger.timeout) }) }, actions: x.actions.map(a => { const { transition: t, ...rest } = a; return t ? { ...rest, transition: { ...t, duration: Math.fround(t.duration) } } : rest; }) }));
  MOCK.storeReactions = round(Math.fround);
  for (const move of ['draw', 'instant']) { r = await runFile(again(move)); equal([move, r.links, r.variantLinks, r.missing], [move, 1, 1, []]); }
  // A delay of 1 ms that is lost is reported, for a screen and for a version of a component
  const timed = bare({ links: [{ from: 'Small one', path: '', name: 'Small one', on: 'delay', delay: 1, to: 'Small two', move: 'sheet' }], variantLinks: [{ component: 'Small switch', from: 'On=No', to: 'On=Yes', on: 'delay', delay: 1, move: 'draw' }] });
  r = await runFile(timed);
  equal([r.links, r.variantLinks, r.missing], [1, 1, []]);
  MOCK.storeReactions = round(t => Math.round(t * 100) / 100);
  r = await runFile(timed);
  equal([r.links, r.variantLinks, r.missing.length], [0, 0, 2]);
});

test('a pack moves only its own sections', async () => {
  const pack = await withSmall();
  const sections = () => pages().flatMap(p => p.children.filter(n => n.type === 'SECTION'));
  const settings = frameOf(2, 'Settings').parent;
  settings.x = -9000; settings.y = -700;
  const places = () => sections().filter(s => !isPack(s)).map(s => [s.name, s.x, s.y]), before = places();
  await runFile(pack);
  equal(places(), before);
  const lies = () => pages().flatMap(p => { const all = p.children; return all.filter(a => isPack(a) && all.some(b => overlap(a, b))).map(n => n.name); });
  equal([lies(), sections().filter(isPack).length], [[], 2]);
  // Screens for a section that is already there go in without pushing it into the next one
  const frame = n => ({ t: 'F', n, l: 'V', sh: 'FIXED', sv: 'FIXED', w: 1280, h: 800, f: 'L:bg/page' });
  const into = frameOf(2, 'Home').parent, beside = () => into.parent.children.filter(b => overlap(into, b)).map(n => n.name), free = beside();
  const r = await runFile(bare({ pack: 'other', sections: [{ page: 'app', name: into.name, extra: 1, cols: 2, frames: [frame('Wide one'), frame('Wide two')] }] }));
  equal([failed(r), beside()], [[], free]);
  equal(places(), before);
  // If it does not fit, the report says so
  settings.x = into.width - 100; settings.y = into.y;
  const r2 = await runFile(bare({ pack: 'third', sections: [{ page: 'app', name: into.name, extra: 1, cols: 1, frames: [frame('Wide three')] }] }));
  equal(r2.notes.filter(n => n.includes('“' + into.name + '” has new parts and lies over “' + settings.name + '”')).length, 1);
});

test('a drawn pack knows which names are shared', async () => {
  await freshFile();
  definePack('names', async () => {
    link2({ from: 'Reports', path: ['Navigation bar', 'Home'], on: 'click', to: 'Accounts', move: 'tab' });
    link2({ from: 'Home', name: 'Month strip', on: 'click', to: 'Accounts', move: 'tab' });
  });
  const pack = await serializePack('names');
  equal(pack.links.map(l => [l.name, l.unique]), [['Home', undefined], ['Month strip', true]]);
  // The finding itself: the tab is renamed, and the category called Home must not get its link
  frameOf(2, 'Reports').findOne(n => n.name === 'Navigation bar').findOne(n => n.name === 'Home').name = 'Renamed by hand';
  const strip = inScreen('Home', 'Month strip');
  strip.parent.insertChild(0, strip);
  const r = await runFile(pack);
  equal([r.links, r.missing.length, go(strip).destinationId], [1, 1, frameOf(2, 'Accounts').id]);
});

test('every test starts from the same finished file', async () => {
  await freshFile();
  const look = () => JSON.stringify([[...facts()], picture(), onPages().map(n => [n.visible, n.characters, n.fills, n.parent.children.indexOf(n), n.el.parentNode === n.parent.el])]), was = look();
  await runFile(await small());
  inScreen('Home', 'Month strip').remove();
  inScreen('Reports', 'Content').resize(100, 100);
  inScreen('Home', 'Review banner').name = 'Renamed by hand';
  await emptyFile();
  await freshFile();
  equal(look() === was, true);
});

const patchPack = (over = {}) => ({ format: 'read-money-pack', version: 1, pack: 'patches', needs: ['Navigation bar', 'Home'], edits: [], components: [], sections: [], links: [], variantLinks: [], flows: [], expect: {}, ...over });
test('a pack can change finished parts, with the same result each time', async () => {
  await freshFile();
  const bar = () => figma.root.children[1].findAllWithCriteria({ types: ['COMPONENT_SET'] }).find(c => c.name === 'Navigation bar').children.find(v => v.name === 'Selected=Home');
  const pack = patchPack({ patches: [
    { on: 'Navigation bar', version: 'Selected=Home', path: '0', name: 'Items', add: { t: 'F', n: 'Added', f: 'L:bg/selected', l: 'H', w: 56, h: 32, sh: 'FIXED', sv: 'FIXED', abs: 1, xy: [20, 6] }, at: 0 },
    { on: 'Home', path: '0', name: 'Status bar', set: [['o', 0.5]] },
    { on: 'Home', path: '0', name: 'Not there', set: [['o', 0]] }
  ] });
  for (const run of [1, 2]) {
    const r = await runFile(pack);
    equal([run, r.steps.filter(s => !s.ok).length, r.patches, r.missing.length], [run, 0, 2, 1]);
    equal(bar().children[0].children.map(k => k.name), ['Added', 'Home', 'Transactions', 'Reports', 'Accounts']);
    equal([bar().children[0].children[0].x, bar().children[0].children[0].y, SC.Home.children[0].opacity], [20, 6, 0.5]);
  }
});
test('a pack can take out an older one', async () => {
  await freshFile();
  const spike = await serializePack('spike');
  await runFile(spike);
  const r = await runFile(patchPack({ replaces: ['spike'] }));
  equal(r.steps.filter(s => !s.ok), []);
  const names = figma.root.children.flatMap(p => p.children.map(s => s.name));
  equal(names.filter(n => /Motion test/.test(n)), []);
  equal(r.screens, 118);
});
