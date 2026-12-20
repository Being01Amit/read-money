// Read Money design builder
// Finishes the Read Money design in the open Figma file. It only adds or replaces
// sections it made itself, plus small repairs to the components and screens already there.
// It has no network access.
// ---------------------------------------------------------------- 1. Drawing helpers
const NS = 'readmoney', MARK = 'made-by-plugin';
const AN = 'Anek Latin', NO = 'Noto Sans';
let V = {}, VD = {}, VID = {}, S = {}, E = {}, C = {}, waiting = [];
let pgDocs, pgLib, pgApp;
const SC = {};                 // finished screens by name
const report = { steps: [], notes: [], missingLinks: [], hotspots: 0, links: 0 };
const say = (type, data) => figma.ui.postMessage(Object.assign({ type }, data));
const rgbOf = v => { let x = v; for (let i = 0; i < 6; i++) { const val = Object.values(x.valuesByMode)[0]; if (val && val.type === 'VARIABLE_ALIAS') x = VID[val.id]; else return val; } return { r: 0, g: 0, b: 0 }; };
const paintOf = (v, o) => { const c = rgbOf(v); const p = figma.variables.setBoundVariableForPaint({ type: 'SOLID', color: { r: c.r, g: c.g, b: c.b } }, 'color', v); return o == null ? p : Object.assign({}, p, { opacity: o }); };
const P = (n, o) => { if (!V[n]) throw new Error('No colour called ' + n); return [paintOf(V[n], o)]; };
const T = (s, st, c = 'text/primary', o = {}) => { const t = figma.createText(), q = S[st]; if (!q) throw new Error('No text style called ' + st); t.fontName = q.fontName; t.fontSize = q.fontSize; t.lineHeight = q.lineHeight; t.characters = String(s); t.fills = P(c); t.name = o.n || String(s).slice(0, 60); if (o.al) t.textAlignHorizontal = o.al; if (o.cut) { t.textTruncation = 'ENDING'; t.maxLines = o.cut; } waiting.push(() => t.setTextStyleIdAsync(q.id)); return t; };
const shadow = (n, name) => { waiting.push(() => n.setEffectStyleIdAsync(E[name].id)); return n; };
const settle = async () => { const w = waiting; waiting = []; for (let i = 0; i < w.length; i += 200) await Promise.all(w.slice(i, i + 200).map(f => f())); };
const F = (name, dir, o = {}, kids = []) => {
  const f = o.comp ? figma.createComponent() : figma.createFrame(); f.name = name; f.layoutMode = dir === 'V' ? 'VERTICAL' : 'HORIZONTAL'; f.primaryAxisSizingMode = 'AUTO'; f.counterAxisSizingMode = 'AUTO'; f.fills = o.bg ? P(o.bg) : []; f.clipsContent = !!o.clip;
  const b = (k, v) => { if (v == null) return; if (V['space/' + v]) f.setBoundVariable(k, V['space/' + v]); else f[k] = v; };
  b('itemSpacing', o.gap); const p = o.p || [0]; const [t, r, bt, l] = p.length === 1 ? [p[0], p[0], p[0], p[0]] : p.length === 2 ? [p[0], p[1], p[0], p[1]] : p; b('paddingTop', t); b('paddingRight', r); b('paddingBottom', bt); b('paddingLeft', l);
  if (o.r) for (const k of ['topLeftRadius', 'topRightRadius', 'bottomLeftRadius', 'bottomRightRadius']) f.setBoundVariable(k, V['corner/' + o.r]);
  if (o.st) { f.strokes = P(o.st); f.strokeWeight = o.sw || 1; f.strokeAlign = 'INSIDE'; }
  f.counterAxisAlignItems = o.al || 'MIN'; f.primaryAxisAlignItems = o.ju || 'MIN';
  if (o.w || o.h) { f.resize(o.w || Math.max(f.width, 1), o.h || Math.max(f.height, 1)); f.layoutSizingHorizontal = o.w ? 'FIXED' : 'HUG'; f.layoutSizingVertical = o.h ? 'FIXED' : 'HUG'; }
  if (o.wrap) { f.layoutWrap = 'WRAP'; f.counterAxisSpacing = o.wrap; }
  for (const k of kids) { if (!k) continue; const [n, z] = Array.isArray(k) ? k : [k]; f.appendChild(n); if (z && z.includes('F')) { if (n.type === 'TEXT') n.textAutoResize = 'HEIGHT'; n.layoutSizingHorizontal = 'FILL'; } if (z && z.includes('V')) n.layoutSizingVertical = 'FILL'; }
  return f;
};
const setP = (i, props) => { const keys = Object.keys(i.componentProperties); const set = {}; for (const [k, val] of Object.entries(props)) { const kk = keys.find(q => q === k || q.startsWith(k + '#')); if (!kk) throw new Error(i.name + ' has no property ' + k); set[kk] = k === 'Icon' ? C['Icon/' + val].id : val; } if (Object.keys(set).length) i.setProperties(set); return i; };
const inst = (n, v, props = {}, name) => { const c = C[n]; if (!c) throw new Error('No component called ' + n); const b = v ? c.children.find(x => x.name === v) : c; if (!b) throw new Error(n + ' has no version ' + v); const i = setP(b.createInstance(), props); if (name) i.name = name; return i; };
const glyph = (i, c) => { for (const g of i.findAll(x => x.name === 'Glyph')) g.fills = P(c); return i; };
const ic = (n, c = 'text/primary', sz = 24) => { const i = C['Icon/' + n].createInstance(); if (sz !== 24) i.resize(sz, sz); i.name = 'Icon'; return glyph(i, c); };
const rect = (w, h, c, r = 0) => { const x = figma.createRectangle(); x.resize(w, h); x.fills = c ? P(c) : []; if (r) x.cornerRadius = r; return x; };
const line = (l = 16, w = 384) => { const r = rect(w - l, 1, 'border/rule'); r.name = 'Rule'; return F('Rule line', 'H', { p: [0, 0, 0, l], w, h: 1 }, [[r, 'F']]); };
const edges = (f, t, b) => { f.strokes = P('border/rule'); f.strokeAlign = 'INSIDE'; f.strokeTopWeight = t; f.strokeBottomWeight = b; f.strokeLeftWeight = 0; f.strokeRightWeight = 0; return f; };
const band = (name, kids, o = {}) => edges(F(name, 'V', Object.assign({ bg: 'bg/surface', w: 384 }, o), kids), 1, 1);
const ruled = (rows, l = 68) => rows.filter(Boolean).flatMap((r, i) => i ? [line(l), r] : [r]);
const pad = (kids, o = {}) => F(o.n || 'Block', 'V', Object.assign({ p: [16], gap: 12, w: 384 }, o), kids);
const gap = h => F('Space', 'V', { w: 384, h }, []);
const over = (f, n, x, y) => { f.appendChild(n); n.layoutPositioning = 'ABSOLUTE'; n.x = x; n.y = y; return n; };
const head = (title, action, name) => inst('Section header', null, Object.assign({ Title: title }, action ? { Action: action } : { 'Show action': false }), name || title);
const btn = (kind, label, name, state = 'Default') => inst('Button', 'Kind=' + kind + ', State=' + state, { Label: label }, name || label);
const iconProp = (i, n) => setP(i, { Icon: n });
// ---------------------------------------------------------------- Screens and sections
const screen = (name, o) => {
  const content = F('Content', 'V', { w: 384, p: [0, 0, o.bottom == null ? 24 : o.bottom, 0] }, o.body); const vp = F('Scroll area', 'V', { w: 384 }, [content]); vp.clipsContent = true; vp.overflowDirection = 'VERTICAL';
  const f = F(name, 'V', { bg: 'bg/page', w: 384, h: 832 }, [inst('Status bar')].concat(o.top)); f.clipsContent = true; f.appendChild(vp); vp.layoutSizingVertical = 'FILL'; for (const n of o.foot || []) f.appendChild(n);
  f.appendChild(o.nav ? inst('Navigation bar', 'Selected=' + o.nav, {}, 'Navigation bar') : inst('Gesture bar'));
  if (o.fab) { const b = inst('Add button', 'State=Default', {}, 'Add payment'); over(f, b, 0, 0); b.x = 384 - 16 - b.width; b.y = 832 - 88 - 16 - 56; }
  if (o.snack) over(f, inst('Snackbar', null, o.snack[1] ? { Text: o.snack[0], Action: o.snack[1] } : { Text: o.snack[0], 'Show action': false }, 'Snackbar'), 16, 832 - 48 - (o.nav ? 88 + (o.fab ? 84 : 16) : 40));
  return f;
};
const sheet = (f, kids) => { over(f, F('Scrim', 'H', { bg: 'bg/scrim', w: 384, h: 832 }, []), 0, 0); const s = F('Sheet', 'V', { bg: 'bg/surface', w: 384 }, kids.concat([inst('Gesture bar')])); s.topLeftRadius = 24; s.topRightRadius = 24; s.clipsContent = true; shadow(s, 'Shadow/Sheet'); over(f, s, 0, 0); s.y = 832 - s.height; return f; };
const dialog = (f, props, confirm) => { over(f, F('Scrim', 'H', { bg: 'bg/scrim', w: 384, h: 832 }, []), 0, 0); const d = inst('Dialog', null, props, 'Dialog'); setP(d.findOne(n => n.name === 'Confirm'), { Label: confirm }); over(f, d, 24, 0); d.y = Math.round((832 - d.height) / 2); return f; };
const tabTop = title => { const t = inst('Top bar, tab', null, { Title: title }); const a = t.children.filter(c => c.name.startsWith('Action')); iconProp(a[0], 'search'); iconProp(a[1], 'settings'); a[0].name = 'Search'; a[1].name = 'Settings'; return t; };
const inner = (title, o = {}) => { const t = inst('Top bar, inner', null, { Title: title, 'Show action 1': !!o.a, 'Show action 2': !!o.b }); if (o.close) iconProp(t.findOne(n => n.name === 'Back'), 'close'); if (o.a) { const q = t.findOne(n => n.name === 'Action 1'); iconProp(q, o.a); q.name = o.an || 'Edit'; } if (o.b) { const q = t.findOne(n => n.name === 'Action 2'); iconProp(q, o.b); q.name = 'Delete'; } return t; };
const li = (title, detail, icon, tr = 'None', val, name) => { const p = { Title: title, Icon: icon }; if (detail) p.Detail = detail; else p['Show detail'] = false; if (val) p.Value = val; const i = inst('List item', 'Trailing=' + tr, p, name || title); const g = i.findOne(n => n.name === 'Glyph'); if (g) g.fills = P('text/ink'); return i; };
const grid = (s, cols = 6) => { const k = s.children; let y = 80; for (let r = 0; r * cols < k.length; r++) { const row = k.slice(r * cols, r * cols + cols); let x = 48, h = 0; for (const f of row) { f.x = x; f.y = y; x += f.width + 64; h = Math.max(h, f.height); } y += h + 80; } let w = 600; for (const f of k) w = Math.max(w, f.x + f.width + 48); s.resizeWithoutConstraints(w, y); };
const section = (page, name, frames, cols) => { const s = figma.createSection(); s.name = name; page.appendChild(s); s.setSharedPluginData(NS, MARK, '1'); for (const f of frames) { s.appendChild(f); SC[f.name] = f; } grid(s, cols); return s; };
const stack = (page, x, gapY = 160) => { let y = 0; for (const s of page.children.filter(n => n.type === 'SECTION' && Math.abs(n.x - x) < 1).sort((a, b) => { const k = q => q.name.replace(/\d+/g, d => d.padStart(3, '0')); return k(a) < k(b) ? -1 : 1; })) { s.y = y; y += s.height + gapY; } };
