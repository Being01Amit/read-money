// ---------------------------------------------------------------- Packs
// A pack adds its own components, sections and links to the finished file. It is drawn here with the same
// helpers as the original design, saved as JSON, and built in Figma by the plugin.
const PACKS = {}, PACK_AFTER = {};
const MOVES = ['instant', 'fade', 'tab', 'screen', 'sheet', 'leave', 'change', 'draw', 'pulse'];
let drawn = null;              // what the pack being drawn has asked for so far
const asked = () => { if (!drawn) throw new Error('This only works while a pack is being drawn'); return drawn; };
const checkTiming = (l, what) => {
  if (!MOVES.includes(l.move)) throw new Error(what + ': no move called ' + l.move);
  if (l.on !== 'click' && l.on !== 'delay') throw new Error(what + ': “on” must be click or delay');
  if (l.on === 'delay' && !(l.delay > 0)) throw new Error(what + ': a delay needs a time in milliseconds');
};

// build draws screens with section(pgApp, …) and components in a new section on pgLib
// after names the packs that must be in the file already
function definePack(id, build, after = []) { if (!id || PACKS[id]) throw new Error('A pack needs a name of its own: ' + id); PACKS[id] = build; PACK_AFTER[id] = after; }
// path says which layer: places such as '3.0.1', or a name or list of names to look through, such as
// ['Navigation bar', 'Home']. Without it, the first visible layer called name is used. A delay without a name starts from the screen.
function link2(link) { checkTiming(link, link.from + ' > ' + link.to); asked().links.push(link); }
function variantLink(link) { checkTiming(link, link.component + ', ' + link.from); asked().variantLinks.push(link); }
function packFlow(name, screen) { asked().flows.push([name, screen]); }
function packEdit(name) { asked().edits.push(name); }
// Takes out the parts of an older pack
function packReplaces(id) { asked().replaces.push(id); }
// Changes a finished component or screen. The change is made in the drawing too, and undone when the pack is finished.
// what may hold set, a list of [kind, value], and add, a layer as JSON, with at for its place
function packPatch(on, version, path, what) {
  const whole = C[on] || SC[on]; if (!whole) throw new Error('Nothing called ' + on + ' to change');
  const root = version ? whole.children.find(v => v.name === version) : whole, n = path === '' ? root : path.split('.').reduce((k, i) => k && k.children[i], root);
  if (!n) throw new Error(on + ' has no layer at ' + path);
  asked().patches.push({ on, ...(version ? { version } : {}), path, name: n.name, ...what });
  for (const [kind, value] of what.set || []) if (kind === 'n') { const old = n.name; n.name = value; asked().undo.push(() => { n.name = old; }); }
}
// Where a layer will be once the changes have put new layers in front of it
const shifted = (patches, part, version, places) => {
  const out = places.slice();
  for (const p of patches) if (p.add && p.at !== undefined && p.on === part && (!p.version || p.version === version)) { const at = p.path === '' ? [] : p.path.split('.'); if (out.length > at.length && at.every((x, i) => x === String(out[i])) && +out[at.length] >= p.at) out[at.length] = +out[at.length] + 1; }
  return out;
};

const shown = (n, screen) => { for (let c = n; c !== screen; c = c.parent) if (c.visible === false) return false; return true; };
function resolveLink(l) {
  // Taken over from an earlier pack, where its place was worked out already
  if (l.raw) { const { raw, ...known } = l; return known; }
  const f = SC[l.from], what = l.from + ' > ' + (l.name || l.path || 'the screen') + ' > ' + l.to;
  if (!f || (l.to !== 'BACK' && !SC[l.to])) throw new Error(what + ': screen missing');
  const places = typeof l.path === 'string' && /^\d+(\.\d+)*$/.test(l.path);
  const n = places ? l.path.split('.').reduce((k, i) => k && k.children[i], f) : l.path || l.name ? pick(f, l.path || l.name) : l.on === 'delay' ? f : null;
  if (!n) throw new Error(what + ': nothing to link from');
  // Inside a component that gets a new layer, the places after it move up by one
  let places2 = MOCK.pathIn(f, n);
  for (let c = f, i = 0; i < places2.length; i++) { c = c.children[MOCK.pathIn(f, n)[i]]; if (c && c.type === 'INSTANCE') { const set = c._main.parent, isSet = set && set.type === 'COMPONENT_SET'; places2 = places2.slice(0, i + 1).concat(shifted(drawn.patches, isSet ? set.name : c._main.name, c._main.name, places2.slice(i + 1))); break; } }
  const out = { from: l.from, path: places2.join('.'), name: n.name, on: l.on, to: l.to, move: l.move };
  // Lets the plugin find a layer that was moved by hand, without taking another one with the same name
  if (f.findAll(x => x.name === n.name && shown(x, f)).length === 1) out.unique = true;
  if (l.on === 'delay') out.delay = l.delay;
  if (l.keep) out.keep = true;
  if (l.swap) out.swap = true;
  return out;
}
// Every component a layer uses, as itself or as an icon put into another one
function usedParts(t, found) {
  if (t.t === 'I') found.add(t.c);
  for (const [, kind, value] of t.ov || []) if (kind === 'p') for (const v of Object.values(value)) if (typeof v === 'string' && v.startsWith('Icon/')) found.add(v);
  for (const k of t.k || []) usedParts(k, found);
}
const twice = list => list.filter((x, i) => list.indexOf(x) !== i);

// Draws the pack in the finished file, reads it back as JSON and removes the drawing again
async function serializePack(id) {
  if (!PACKS[id]) throw new Error('No pack called ' + id);
  await openFile();
  const pages = [pgApp, pgDocs, pgLib];
  for (const k in SC) delete SC[k];
  for (const s of pgApp.children) for (const f of s.children) SC[f.name] = f;
  const before = new Set(pages.flatMap(p => p.children.flatMap(s => [s, ...s.children])).map(n => n.id));
  const taken = [...Object.keys(SC), ...Object.keys(C)];
  const fresh = n => n.children.filter(k => !before.has(k.id));
  drawn = { links: [], variantLinks: [], flows: [], edits: [], patches: [], replaces: [], undo: [] };
  try {
    await PACKS[id]();
    await settle();
    const loose = pages.flatMap(fresh).filter(n => n.type !== 'SECTION').map(n => n.name);
    if (loose.length) throw new Error('Drawn but not put in a section: ' + loose.join(', '));
    const { ser, part, texts, loose: plain } = serializer(), expect = {}, sections = [], components = [];
    for (const s of pgLib.children) for (const c of fresh(s)) { components.push({ ...part(c), section: s.name }); C[c.name] = c; }
    for (const [page, key] of [[pgApp, 'app'], [pgDocs, 'docs']]) for (const s of page.children) {
      const frames = fresh(s);
      if (!frames.length) continue;
      sections.push({ page: key, name: s.name, extra: before.has(s.id) ? 1 : 0, cols: frames.filter(f => f.y === frames[0].y).length, frames: frames.map(f => ser(f, 1)) });
      if (key === 'app') for (const f of frames) { expect[f.name] = texts(f); SC[f.name] = f; }
    }
    if (plain().length) throw new Error('These layers have a colour that is not a token: ' + plain().join(', '));
    const own = [...Object.keys(expect), ...components.map(c => c.name)];
    const made = [...sections.filter(s => s.page === 'app').flatMap(s => s.frames.map(f => f.n)), ...components.map(c => c.name)];
    const clash = [...twice(made), ...made.filter(n => taken.includes(n))];
    if (clash.length) throw new Error('These names are already used: ' + clash.join(', '));
    const links = drawn.links.map(resolveLink), { variantLinks, flows, edits, patches, replaces } = drawn;
    const move = t => { if (t.t === 'I') for (const o of t.ov || []) if (o[0] !== '') o[0] = shifted(patches, t.c, t.v, o[0].split('.')).join('.'); for (const k of t.k || []) move(k); };
    for (const t of [...components.flatMap(c => c.set || [c.one]), ...sections.flatMap(s => s.frames)]) move(t);
    for (const v of variantLinks) for (const n of [v.from, v.to]) if (!C[v.component] || !C[v.component].children.some(k => k.name === n)) throw new Error(v.component + ' has no version ' + n);
    for (const [name, screen] of flows) if (!SC[screen]) throw new Error('The journey ' + name + ' starts at a missing screen: ' + screen);
    // A layer holds one link, so a second one would silently win
    const same = twice([...links.map(l => l.from + ' > ' + l.name + ' at ' + l.path), ...variantLinks.map(v => v.component + ', ' + v.from)]);
    if (same.length) throw new Error('These have more than one link: ' + same.join(', '));
    const used = new Set([...links.flatMap(l => [l.from, l.to]), ...flows.map(f => f[1]), ...variantLinks.map(v => v.component), ...patches.map(p => p.on)]);
    for (const t of [...components.flatMap(c => c.set || [c.one]), ...sections.flatMap(s => s.frames)]) usedParts(t, used);
    const needs = [...used].filter(n => n !== 'BACK' && !own.includes(n)).sort();
    return { format: 'read-money-pack', version: 1, pack: id, needs, edits, patches, replaces, components, sections, links, variantLinks, flows, expect };
  } finally {
    drawn.undo.reverse().forEach(f => f());
    drawn = null;
    for (const p of pages) for (const s of p.children) if (before.has(s.id)) fresh(s).forEach(n => n.remove()); else s.remove();
  }
}

// ---------------------------------------------------------------- Parts that several packs draw
const atIn = (n, root) => { const a = n.absoluteBoundingBox, b = root.absoluteBoundingBox; return { x: a.x - b.x, y: a.y - b.y, w: a.width, h: a.height }; };
const tenth = v => Math.round(v * 10) / 10;
// The blocks of a skeleton, read from a finished area, so nothing can jump
const WHOLE = /^(Icon\/.*|Category icon|Source badge|Chart bar|Broken chart bar|Button|Filter chip|Status tag|Share segment|Switch)$/;
function skeletonBlocks(area) {
  const home = area.el.getBoundingClientRect(), out = [];
  const add = (b, kind, r) => { if (b.y < home.height && b.y + b.h > 0 && b.w > 0.5 && b.h > 0.5) out.push({ x: tenth(b.x), y: tenth(b.y), w: tenth(b.w), h: tenth(b.h), kind, r: Math.min(r, b.h / 2) }); };
  const token = k => { const f = (k.fills || [])[0], v = f && f.boundVariables && f.boundVariables.color; return v ? MOCK.vars.get(v.id).name : ''; };
  const words = k => {                           // one block for each line of text, as wide as its words
    const r = document.createRange(), rows = new Map(); r.selectNodeContents(k.el);
    for (const c of r.getClientRects()) { const y = Math.round(c.y), o = rows.get(y); rows.set(y, o ? { x: Math.min(o.x, c.x), e: Math.max(o.e, c.right), y: c.y, h: c.height } : { x: c.x, e: c.right, y: c.y, h: c.height }); }
    for (const c of rows.values()) { const size = Math.min(k.fontSize, c.h); add({ x: c.x - home.x, y: c.y - home.y + (c.h - size) / 2, w: c.e - c.x, h: size }, 'block', 4); }
  };
  const walk = k => {
    if (k.visible === false || k.opacity === 0) return;
    if (k.type === 'TEXT') return words(k);
    const b = atIn(k, area), main = k.type !== 'INSTANCE' ? '' : k._main.parent.type === 'COMPONENT_SET' ? k._main.parent.name : k._main.name;
    if (WHOLE.test(main)) return add(b, 'block', 8);
    if (k.type === 'RECTANGLE') return add(b, b.h <= 1.5 ? 'rule' : 'block', 2);
    const fill = token(k);
    if (fill === 'bg/surface' && b.w > 300) add(b, 'surface', 0);
    for (const c of k.children || []) walk(c);
  };
  for (const k of area.children) if (k.visible !== false) walk(k);
  return { w: Math.round(home.width), h: home.height, out };
}
function skeletonSet(name, { w, h, out }, x, y, sec) {
  const TONE = { A: 'chart/track', B: 'bg/selected', Still: 'chart/track' };
  const version = k => {
    const c = figma.createComponent(); c.name = 'Tone=' + k; c.resize(w, h); c.fills = P('bg/page'); c.clipsContent = true;
    out.forEach((b, i) => { const r = rect(b.w, b.h, { surface: 'bg/surface', rule: 'border/rule' }[b.kind] || TONE[k], b.kind === 'block' ? b.r : 0); r.name = b.kind[0].toUpperCase() + b.kind.slice(1) + ' ' + (i + 1); c.appendChild(r); r.x = b.x; r.y = b.y; });
    return c;
  };
  asSet(Object.keys(TONE).map(version), name, 'Blocks have the size and place of the real content. Fades between two tones, 1.2 seconds each way. Tone=Still is for reduced motion.', 3, x, y, sec);
  variantLink({ component: name, from: 'Tone=A', to: 'Tone=B', on: 'delay', delay: 1, move: 'pulse' });
  variantLink({ component: name, from: 'Tone=B', to: 'Tone=A', on: 'delay', delay: 1, move: 'pulse' });
  return name;
}
// Spending so far this month against last month, one step for each day
function runningBand(state, day, done, wide = 352) {
  const box = (name, w, h, fill, clip) => { const f = figma.createFrame(); f.name = name; f.resize(w, h); f.fills = fill ? P(fill) : []; f.clipsContent = !!clip; return f; };
  const put = (parent, n, x, y) => { parent.appendChild(n); n.x = x; n.y = y; return n; };
  const total = (a, b) => { let t = 0; return eachDay(a, b).map(d => (t += sum(within(d, d), spend))); };
  const now = total('2026-12-01', '2026-12-15'), was = total('2026-11-01', '2026-11-30'), MAX = 40000, TOP = 20, PLOT = 110, SLOT = wide / 31;
  window.runningTotals = { now, was };
  const y = v => TOP + PLOT - v / MAX * PLOT, dayX = d => (d - 1) * SLOT;
  const steps = (parent, list, name, colour, thick, dashed) => {
    const g = put(parent, box(name, wide, TOP + PLOT + 2, null), 0, 0); let last = 0;
    list.forEach((v, i) => {
      if (Math.round(y(last) - y(v)) >= 1) { const r = rect(thick, y(last) - y(v) + thick, colour); r.name = 'Rise, day ' + (i + 1); put(g, r, tenth(dayX(i + 1)), tenth(y(v) - thick / 2)); }
      const line = rect(dashed ? SLOT * 0.6 : SLOT + thick, thick, colour); line.name = 'Day ' + (i + 1); put(g, line, tenth(dayX(i + 1) + (dashed ? SLOT * 0.2 : 0)), tenth(y(v) - thick / 2)); last = v;
    });
    return g;
  };
  const compare = d => { const n = now[d - 1], w = was[d - 1]; return inr(n) + ' by ' + d + ' December, ' + inr(Math.abs(n - w)) + (n >= w ? ' more' : ' less') + ' than by ' + d + ' November'; };
    const c = box('Chart', wide, 152, null); c.clipsContent = false;
    steps(c, was, 'November', 'chart/previous', 1.5, true); steps(c, now, 'December', 'chart/spend', 2.5, false);
    if (state === '12 December') { const m = rect(1, PLOT + TOP, 'border/strong'); m.name = 'Chosen day'; put(c, m, tenth(dayX(12) + SLOT / 2), 0); for (const [v, n, k] of [[was[11], 'November', 'chart/previous'], [now[11], 'December', 'chart/spend']]) { const p = rect(8, 8, k, 4); p.name = 'Point, ' + n; p.strokes = P('bg/surface'); p.strokeWeight = 1.5; put(c, p, tenth(dayX(12) + SLOT / 2 - 3.5), tenth(y(v) - 4)); } }
    const hole = put(c, box('Cover area', wide + 2, TOP + PLOT, null, true), 0, 0), cover = rect(wide + 2, TOP + PLOT, 'bg/surface'); cover.name = 'Cover'; put(hole, cover, done ? wide + 2 : 0, 0);
    const base = rect(wide, 1, 'border/strong'); base.name = 'Ruled line'; put(c, base, 0, TOP + PLOT);
    const text = (s, style, colour, x, ty, w, al) => { const t = T(s, style, colour); put(c, t, x, ty); if (w) { t.resize(w, t.height); t.textAutoResize = 'HEIGHT'; t.textAlignHorizontal = al; } };
    text('November, ' + inr(was[29]), 'Label/Medium', 'text/secondary', wide - 200, 0, 200, 'RIGHT');
    text('December, ' + inr(now[14]), 'Label/Medium', 'text/ink', tenth(dayX(16) + 8), tenth(y(now[14]) + 10));
    for (const d of [1, 8, 15, 22, 29]) text(String(d), 'Figures/Axis', d === 15 ? 'text/primary' : 'text/secondary', Math.max(0, Math.min(wide - 24, dayX(d) + SLOT / 2 - 12)), TOP + PLOT + 6, 24, 'CENTER');
    const words = T(compare(day), 'Body/Large', 'text/primary', { n: 'Comparison' }); words.resize(wide, 24); words.textAutoResize = 'HEIGHT';
    return F('State=' + state, 'V', { comp: 1, bg: 'bg/surface', w: wide + 32 }, [head('Running total'), F('Content', 'V', { w: wide + 32, p: [12, 16, 16, 16], gap: 12 }, [F('Comparison area', 'V', { w: wide, h: 48 }, [words]), c])]);
}
