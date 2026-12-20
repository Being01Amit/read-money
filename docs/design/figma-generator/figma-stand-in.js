// Stand-in for the Figma plugin API, drawn with real browser layout.
(() => {
let uid = 100;
const byId = new Map();
// storeReactions can stand in for a Figma that changes or ignores links: it gets the new and the old ones, and returns what is stored
const M = window.MOCK = { strict: false, blockInstanceReactions: false, storeReactions: null, alias: {}, warnings: [], byId };
const px = n => n + 'px';
const vars = new Map(), colls = new Map();
const resolve = v => { let x = v; for (let i = 0; i < 6 && x && x.type === 'VARIABLE_ALIAS'; i++) x = [...vars.get(x.id).values.values()][0]; return x; };
const varVal = id => resolve([...vars.get(id).values.values()][0]);
const css = p => { let c = p.color, a = p.opacity == null ? 1 : p.opacity; if (p.boundVariables && p.boundVariables.color) { c = varVal(p.boundVariables.color.id); } const al = (c.a == null ? 1 : c.a) * a; return `rgba(${Math.round(c.r * 255)},${Math.round(c.g * 255)},${Math.round(c.b * 255)},${al})`; };
const solid = fs => { const f = (fs || []).filter(p => p.visible !== false && p.type === 'SOLID'); return f.length ? css(f[f.length - 1]) : null; };
const W = { Regular: 400, Medium: 500, SemiBold: 600, Bold: 700 };
const isAL = n => n && n._.layoutMode && n._.layoutMode !== 'NONE';
const CONTAINER = new Set(['FRAME', 'COMPONENT', 'INSTANCE', 'COMPONENT_SET', 'SECTION', 'PAGE']);
const topInst = n => { let t = null; for (let c = n; c; c = c.parent) if (c.type === 'INSTANCE') t = c; return t; };
const pathIn = (t, n) => { const p = []; for (let c = n; c !== t; c = c.parent) p.unshift(c.parent._kids.indexOf(c)); return p; };
const rec = (n, k, v) => { const t = topInst(n); if (!t) return; if (n === t && !['fills', 'strokes', 'p'].includes(k)) return; (t._ov = t._ov || []).push([pathIn(t, n), k, v]); };
M.pathIn = pathIn; M.topInst = topInst;
class Node {
  constructor(type, opt = {}) {
    this.id = opt.id || ('M' + (uid++)); this.type = type; byId.set(this.id, this);
    this._ = { name: opt.name || type, x: 0, y: 0, w: 100, h: 100, visible: true, opacity: 1, fills: [], strokes: [], strokeWeight: 1, strokeAlign: 'INSIDE', layoutMode: 'NONE', itemSpacing: 0, paddingTop: 0, paddingRight: 0, paddingBottom: 0, paddingLeft: 0, primaryAxisAlignItems: 'MIN', counterAxisAlignItems: 'MIN', sh: 'FIXED', sv: 'FIXED', layoutPositioning: 'AUTO', clipsContent: false, effects: [], layoutWrap: 'NO_WRAP', counterAxisSpacing: 0, overflowDirection: 'NONE', bound: {} };
    this._kids = []; this.parent = null; this.inInst = false;
    this.el = document.createElement('div'); this.el.dataset.n = type; this.el.__node = this;
    if (type === 'FRAME' || type === 'COMPONENT') this._.fills = [{ type: 'SOLID', color: { r: 1, g: 1, b: 1 } }];
    if (type === 'RECTANGLE' || type === 'ELLIPSE') this._.fills = [{ type: 'SOLID', color: { r: .85, g: .85, b: .85 } }];
    this.reactions = []; this._defs = {}; this._props = {};
  }
  get name() { return this._.name; } set name(v) { this._.name = v; if (this.inInst) rec(this, 'name', v); }
  get removed() { return !!this._removed; }
  get children() { if (this.type === 'PAGE' && M.strict && M.figma.currentPage !== this && !this._loaded) throw new Error('page not loaded: ' + this.name); return this._kids.slice(); }
  _sync(deep) {
    const s = this.el.style, p = this._, par = this.parent, al = isAL(this), pal = isAL(par) && p.layoutPositioning !== 'ABSOLUTE';
    s.boxSizing = 'border-box'; s.margin = 0; s.position = this.type === 'PAGE' ? 'absolute' : pal ? 'relative' : 'absolute';
    if (!pal) { s.left = px(p.x); s.top = px(p.y); } else { s.left = s.top = ''; }
    s.display = p.visible ? (al ? 'flex' : 'block') : 'none'; s.opacity = p.opacity;
    if (al) { s.flexDirection = p.layoutMode === 'HORIZONTAL' ? 'row' : 'column'; s.columnGap = px(p.layoutMode === 'HORIZONTAL' ? p.itemSpacing : 0); s.rowGap = px(p.layoutMode === 'VERTICAL' ? p.itemSpacing : p.counterAxisSpacing); s.flexWrap = p.layoutWrap === 'WRAP' ? 'wrap' : 'nowrap'; const j = { MIN: 'flex-start', CENTER: 'center', MAX: 'flex-end', SPACE_BETWEEN: 'space-between' }; s.justifyContent = j[p.primaryAxisAlignItems]; s.alignItems = { MIN: 'flex-start', CENTER: 'center', MAX: 'flex-end', BASELINE: 'baseline' }[p.counterAxisAlignItems]; s.alignContent = 'flex-start'; // The real file counts inside lines as part of the layout, so they take room like padding
      const line = k => solid(p.strokes) && p.strokeAlign === 'INSIDE' && this.type !== 'COMPONENT_SET' ? (p['stroke' + k + 'Weight'] != null ? p['stroke' + k + 'Weight'] : p.strokeWeight || 0) : 0;
      s.padding = ['Top', 'Right', 'Bottom', 'Left'].map(k => px(p['padding' + k] + line(k))).join(' '); }
    const ph = pal && par._.layoutMode === 'HORIZONTAL', pv = pal && par._.layoutMode === 'VERTICAL';
    let grow = 0; s.alignSelf = ''; s.minWidth = s.minHeight = '';
    const sh = p.sh, sv = p.sv;
    if (sh === 'FILL' && pal) { if (ph) { grow = 1; s.width = 'auto'; s.minWidth = 0; } else { s.alignSelf = 'stretch'; s.width = 'auto'; s.minWidth = 0; } } else s.width = sh === 'HUG' ? 'max-content' : px(p.w);
    if (sv === 'FILL' && pal) { if (pv) { grow = 1; s.height = 'auto'; s.minHeight = 0; } else { s.alignSelf = 'stretch'; s.height = 'auto'; } } else s.height = sv === 'HUG' ? 'auto' : px(p.h);
    if (!pal && par && par.type === 'INSTANCE' && p.constraints && p.constraints.horizontal === 'SCALE') { /* SCALEKIDS */ s.left = (p.x / par._.w * 100) + '%'; if (sh === 'FIXED') s.width = (p.w / par._.w * 100) + '%'; }
    if (p.minHeight) s.minHeight = px(p.minHeight); if (p.minWidth) s.minWidth = px(p.minWidth);
    s.flex = grow ? '1 1 0px' : '0 0 auto'; if (grow && ph) s.minWidth = 0;
    s.overflow = p.clipsContent ? 'hidden' : 'visible';
    const fill = solid(p.fills); const sh_ = [];
    if (this.type === 'TEXT') {
      s.color = fill || 'transparent'; s.fontFamily = `"${p.fontName.family}"`; s.fontWeight = W[p.fontName.style] || 400; s.fontSize = px(p.fontSize); s.lineHeight = p.lineHeight && p.lineHeight.unit === 'PIXELS' ? px(p.lineHeight.value) : 'normal'; s.textAlign = (p.textAlignHorizontal || 'LEFT').toLowerCase();
      if (p.maxLines === 1) { s.whiteSpace = 'nowrap'; s.overflow = 'hidden'; s.textOverflow = 'ellipsis'; } else s.whiteSpace = p.textAutoResize === 'WIDTH_AND_HEIGHT' ? 'pre' : 'pre-wrap';
      if (p.textAutoResize === 'WIDTH_AND_HEIGHT' && sh !== 'FILL') s.width = 'max-content'; if (p.textAutoResize !== 'NONE') s.height = 'auto';
      this.el.textContent = p.characters;
    } else if (this.type === 'VECTOR' && p.glyph) {
      s.position = 'absolute'; s.left = s.top = 0; s.width = s.height = '100%'; s.color = fill || 'transparent'; s.fontFamily = '"Material Symbols Rounded"'; s.fontSize = '100cqw'; s.lineHeight = 1; s.whiteSpace = 'nowrap'; s.fontFeatureSettings = '"liga"'; s.overflow = 'hidden'; this.el.textContent = p.glyph; if (this.parent) this.parent.el.style.containerType = 'size';
    } else if (this.type !== 'PAGE') s.backgroundColor = fill || 'transparent';
    const r = k => p[k] != null ? p[k] : (p.cornerRadius || 0);
    s.borderRadius = this.type === 'ELLIPSE' ? '50%' : ['topLeftRadius', 'topRightRadius', 'bottomRightRadius', 'bottomLeftRadius'].map(k => px(Math.min(r(k), 999))).join(' ');
    const sk = solid(p.strokes);
    if (sk && this.type !== 'SECTION') { const t = p.strokeTopWeight, b = p.strokeBottomWeight, l = p.strokeLeftWeight, q = p.strokeRightWeight; if (t != null || b != null || l != null || q != null) { const d = p.strokeWeight || 0; const g = v => v == null ? d : v; if (g(t)) sh_.push(`inset 0 ${g(t)}px 0 ${sk}`); if (g(b)) sh_.push(`inset 0 -${g(b)}px 0 ${sk}`); if (g(l)) sh_.push(`inset ${g(l)}px 0 0 ${sk}`); if (g(q)) sh_.push(`inset -${g(q)}px 0 0 ${sk}`); } else sh_.push(`inset 0 0 0 ${p.strokeWeight}px ${sk}`); }
    for (const e of p.effects) if (e.type === 'DROP_SHADOW') sh_.push(`${e.offset.x}px ${e.offset.y}px ${e.radius}px ${css({ color: e.color })}`);
    s.boxShadow = sh_.join(',');
    if (deep) this._kids.forEach(k => k._sync());
  }
  _attach(par, idx) { if (this.parent) { const i = this.parent._kids.indexOf(this); if (i >= 0) this.parent._kids.splice(i, 1); } this.parent = par; if (idx == null || idx >= par._kids.length) { par._kids.push(this); par.el.appendChild(this.el); } else { par.el.insertBefore(this.el, par._kids[idx].el); par._kids.splice(idx, 0, this); } if (!isAL(par)) { if (this._.sh === 'FILL') { this._.sh = 'FIXED'; } if (this._.sv === 'FILL') this._.sv = 'FIXED'; } this._sync(true); }
  appendChild(n) { if (!CONTAINER.has(this.type)) throw new Error('cannot append to ' + this.type); if (this.inInst || this.type === 'INSTANCE') throw new Error('Cannot move node. New parent is an instance or is inside of an instance'); if (n.inInst) throw new Error('cannot move a layer out of an instance'); n._attach(this); }
  insertChild(i, n) { n._attach(this, i); }
  remove() { if (this._removed) throw new Error('in remove: The node with id ' + this.id + ' does not exist'); if (this.inInst) throw new Error('Removing this node is not allowed'); if (this.parent) { const i = this.parent._kids.indexOf(this); this.parent._kids.splice(i, 1); } this.el.remove(); this._removed = true; this.findAll().forEach(n => { n._removed = true; }); }
  get width() { return this.el.getBoundingClientRect().width / (M.scale || 1); } get height() { return this.el.getBoundingClientRect().height / (M.scale || 1); }
  set width(_) { throw new Error('width is read-only'); } set height(_) { throw new Error('height is read-only'); }
  resize(w, h) { if (this.inInst && !(this.type === 'INSTANCE' && !this.parent.inInst && this.parent.type !== 'INSTANCE')) { M.warnings.push('resize ignored inside instance: ' + this.name); return; } if (!(w >= 0.01) || !(h >= 0.01)) throw new Error('resize needs values >= 0.01, got ' + w + ',' + h + ' on ' + this.name); this._.w = w; this._.h = h; this._.sh = 'FIXED'; this._.sv = 'FIXED'; if (this.type === 'TEXT') this._.textAutoResize = 'NONE'; this._sync(true); this._scaleKids(); }
  _scaleKids() { }
  resizeWithoutConstraints(w, h) { this._.w = w; this._.h = h; this._sync(); }
  get layoutSizingHorizontal() { return this._.sh; } get layoutSizingVertical() { return this._.sv; }
  _size(axis, v) {
    const pal = isAL(this.parent) && this._.layoutPositioning !== 'ABSOLUTE';
    if (v === 'FILL' && !pal) throw new Error('FILL can only be set on children of auto-layout frames: ' + this.name);
    if (v === 'HUG' && !isAL(this) && this.type !== 'TEXT') throw new Error('HUG can only be set on auto-layout frames: ' + this.name);
    const cur = axis === 'h' ? this.width : this.height; if (v === 'FIXED' && this._['s' + axis] !== 'FIXED') this._[axis === 'h' ? 'w' : 'h'] = cur; this._['s' + axis] = v; if (this.type === 'TEXT' && axis === 'h' && v === 'FILL' && this._.textAutoResize === 'WIDTH_AND_HEIGHT') this._.textAutoResize = 'HEIGHT'; this._sync();
  }
  set layoutSizingHorizontal(v) { this._size('h', v); } set layoutSizingVertical(v) { this._size('v', v); }
  set primaryAxisSizingMode(v) { const a = this._.layoutMode === 'HORIZONTAL' ? 'sh' : 'sv'; if (v === 'AUTO') this._[a] = 'HUG'; else this._size(a[1], 'FIXED'); this._sync(); }
  set counterAxisSizingMode(v) { const a = this._.layoutMode === 'HORIZONTAL' ? 'sv' : 'sh'; if (v === 'AUTO') this._[a] = 'HUG'; else this._size(a[1], 'FIXED'); this._sync(); }
  set layoutMode(v) { this._.layoutMode = v; if (v !== 'NONE') { } this._sync(true); } get layoutMode() { return this._.layoutMode; }
  setBoundVariable(k, v) { if (!v) throw new Error('missing variable for ' + k); this._.bound[k] = { type: 'VARIABLE_ALIAS', id: v.id }; this[k] = varVal(v.id); }
  get boundVariables() { return this._.bound; }
  findAll(fn) { const o = []; const w = n => n._kids.forEach(c => { if (!fn || fn(c)) o.push(c); w(c); }); w(this); return o; }
  findOne(fn) { let r = null; const w = n => { for (const c of n._kids) { if (r) return; if (fn(c)) { r = c; return; } w(c); } }; w(this); return r; }
  findChild(fn) { return this._kids.find(fn) || null; } findChildren(fn) { return this._kids.filter(fn || (() => true)); }
  findAllWithCriteria({ types, sharedPluginData: d }) { return this.findAll(n => (!types || types.includes(n.type)) && (!d || d.keys.some(k => n.getSharedPluginData(d.namespace, k)))); }
  async loadAsync() { this._loaded = true; }
  async screenshot() { }
  async exportAsync() { return new Uint8Array([137, 80, 78, 71]); }
  clone() { if (this.type === 'COMPONENT') throw new Error('mock: no component clone'); const c = copy(this, false); M.figma.currentPage._kids.includes(this) ? c._attach(this.parent) : c._attach(this.parent); return c; }
  get absoluteTransform() { const a = this.el.getBoundingClientRect(), b = page(this).el.getBoundingClientRect(); const k = M.scale || 1; return [[1, 0, (a.x - b.x) / k], [0, 1, (a.y - b.y) / k]]; }
  get absoluteBoundingBox() { const t = this.absoluteTransform; return { x: t[0][2], y: t[1][2], width: this.width, height: this.height }; }
  // components
  addComponentProperty(name, type, def) { const k = name + '#' + (uid++) + ':0'; this._defs[k] = { type, defaultValue: def }; return k; }
  deleteComponentProperty(k) { delete this._defs[k]; const w = n => { if (n._refs) for (const a of Object.keys(n._refs)) if (n._refs[a] === k) delete n._refs[a]; n._kids.forEach(w); }; w(this); }
  get componentPropertyDefinitions() { if (this.type === 'COMPONENT' && this.parent && this.parent.type === 'COMPONENT_SET') throw new Error('Can only get component property definitions of a component set or non-variant component'); const o = { ...this._defs }; if (this.type === 'COMPONENT_SET') { const vs = {}; this._kids.forEach(c => Object.entries(parse(c.name)).forEach(([k, v]) => (vs[k] = vs[k] || new Set()).add(v))); for (const k in vs) o[k] = { type: 'VARIANT', variantOptions: [...vs[k]] }; } return o; }
  get componentPropertyReferences() { return this._refs || null; } set componentPropertyReferences(v) { this._refs = v; const o = ownerOf(this); if (o && v && v.visible && o._defs[v.visible]) { this._.visible = o._defs[v.visible].defaultValue; this._sync(); } }
  createInstance() { if (this.type !== 'COMPONENT') throw new Error('createInstance on ' + this.type); const i = new Node('INSTANCE', { name: this.parent && this.parent.type === 'COMPONENT_SET' ? this.parent.name : this.name }); i._main = this; i._ov = []; i._pd = { ...this._pd }; i._ = { ...this._, name: i._.name, x: 0, y: 0, bound: { ...this._.bound } }; fillInstance(i); i._attach(M.figma.currentPage); return i; }
  get mainComponent() { if (M.strict) throw new Error('mainComponent is not available, use getMainComponentAsync'); return this._main; } async getMainComponentAsync() { return this._main; }
  get componentProperties() { if (this.type !== 'INSTANCE') throw new Error('not an instance'); const d = defsOf(this._main), o = {}; for (const k in d) o[k] = { type: d[k].type, value: k in this._props ? this._props[k] : d[k].defaultValue }; if (this._main.parent && this._main.parent.type === 'COMPONENT_SET') for (const [k, v] of Object.entries(parse(this._main.name))) o[k] = { type: 'VARIANT', value: v }; return o; }
  setProperties(ps) { const cur = this.componentProperties; rec(this, 'p', Object.fromEntries(Object.entries(ps).map(([k, v]) => [k.split('#')[0], cur[k] && cur[k].type === 'INSTANCE_SWAP' ? byId.get(v).name : v]))); for (const k in ps) { if (!(k in cur)) throw new Error('Unable to find property ' + k + ' on ' + this.name); if (cur[k].type === 'VARIANT') { const want = { ...parse(this._main.name), [k]: ps[k] }; const set = this._main.parent; const m = set._kids.find(c => { const q = parse(c.name); return Object.keys(want).every(z => q[z] === want[z]); }); if (!m) throw new Error('Unable to find a variant with ' + JSON.stringify(want)); this._main = m; const keep = { w: this._.w, h: this._.h, sh: this._.sh, sv: this._.sv, x: this._.x, y: this._.y, name: this._.name, visible: this._.visible, layoutPositioning: this._.layoutPositioning }; this._ = { ...m._, ...(keep.sh === 'FILL' ? keep : { ...keep, w: m._.w, h: m._.h, sh: m._.sh, sv: m._.sv }), bound: { ...m._.bound } }; fillInstance(this); } else { if (cur[k].type === 'INSTANCE_SWAP' && !byId.get(ps[k])) throw new Error('swap target missing'); this._props[k] = ps[k]; applyProps(this, { [k]: ps[k] }); } } this._sync(true); }
  async setTextStyleIdAsync(id) { this._.textStyleId = id; const s = byId.get(id); Object.assign(this._, { fontName: s.fontName, fontSize: s.fontSize, lineHeight: s.lineHeight }); this._sync(); }
  async setEffectStyleIdAsync(id) { this._.effectStyleId = id; this._.effects = byId.get(id).effects; this._sync(); }
  get textStyleId() { return this._.textStyleId || ''; } set textStyleId(id) { if (M.strict) throw new Error('Cannot assign textStyleId in dynamic-page mode'); const s = byId.get(id); Object.assign(this._, { textStyleId: id, fontName: s.fontName, fontSize: s.fontSize, lineHeight: s.lineHeight }); this._sync(); }
  get effectStyleId() { return this._.effectStyleId || ''; } set effectStyleId(id) { if (M.strict) throw new Error('Cannot assign effectStyleId in dynamic-page mode'); this._.effectStyleId = id; this._.effects = byId.get(id).effects; this._sync(); }
  async setReactionsAsync(rs) { if (this.inInst && M.blockInstanceReactions) throw new Error('mock: reactions blocked inside instance'); for (const r of rs) { if (!r.trigger || !r.actions || !r.actions.length) throw new Error('bad reaction'); if (r.trigger.type === 'AFTER_TIMEOUT' && !(Number.isFinite(r.trigger.timeout) && r.trigger.timeout >= 0)) throw new Error('AFTER_TIMEOUT needs a number of seconds'); for (const a of r.actions) if (a.type === 'NODE') { const d = byId.get(a.destinationId); if (!d) throw new Error('destination missing'); if (['NAVIGATE', 'SWAP'].includes(a.navigation) && !(d.type === 'FRAME' && ['PAGE', 'SECTION'].includes(d.parent.type))) throw new Error('Reaction destination must be a top-level frame'); if (page(d) !== page(this)) throw new Error('destination on another page');
    if (a.transition === undefined || a.transition && !(a.transition.duration > 0 && a.transition.easing)) throw new Error('a transition is null, or has an easing and a duration');
    if (a.navigation === 'CHANGE_TO') { const v = variantOf(this); if (!v || d === v || d.parent !== v.parent) throw new Error('CHANGE_TO only works between variants of one set'); }
    else if (r.trigger.type === 'AFTER_TIMEOUT' && !topFrame(this)) throw new Error('AFTER_TIMEOUT only works on a top-level frame'); } }
    // Like Figma, a link to the screen the layer is on is not stored
    const now = rs.filter(r => !r.actions.some(a => a.navigation === 'NAVIGATE' && holds(byId.get(a.destinationId), this)));
    this.reactions = M.storeReactions ? M.storeReactions(now, this.reactions) : now; }
  setSharedPluginData(n, k, v) { (this._pd = this._pd || {})[n + k] = v; } getSharedPluginData(n, k) { return (this._pd || {})[n + k] || ''; } setPluginData(k, v) { this.setSharedPluginData('', k, v); } getPluginData(k) { return this.getSharedPluginData('', k); }
}
for (const k of ['x', 'y', 'visible', 'opacity', 'fills', 'strokes', 'strokeWeight', 'strokeAlign', 'strokeTopWeight', 'strokeBottomWeight', 'strokeLeftWeight', 'strokeRightWeight', 'itemSpacing', 'paddingTop', 'paddingRight', 'paddingBottom', 'paddingLeft', 'primaryAxisAlignItems', 'counterAxisAlignItems', 'layoutPositioning', 'clipsContent', 'effects', 'layoutWrap', 'counterAxisSpacing', 'overflowDirection', 'cornerRadius', 'topLeftRadius', 'topRightRadius', 'bottomLeftRadius', 'bottomRightRadius', 'minHeight', 'minWidth', 'characters', 'fontName', 'fontSize', 'lineHeight', 'letterSpacing', 'textAlignHorizontal', 'textAutoResize', 'textTruncation', 'maxLines', 'constraints', 'description', 'dashPattern', 'arcData'])
  Object.defineProperty(Node.prototype, k, { get() { return this._[k]; }, set(v) { if (v === undefined) throw new Error('undefined for ' + k + ' on ' + this.name); if (k === 'fills' || k === 'strokes') { if (!Array.isArray(v)) throw new Error('paints must be an array'); v.forEach(q => { if (!q || !q.type) throw new Error('bad paint on ' + this.name); }); } if (k === 'characters') { if (typeof v !== 'string') throw new Error('characters must be a string'); const ref = this._refs && this._refs.characters; this._.characters = v; if (ref && !this.inInst) { const o = ownerOf(this); if (o && o._defs[ref]) { o._defs[ref].defaultValue = v; if (o.type === 'COMPONENT_SET') { const w = n => { if (n._refs && n._refs.characters === ref) { n._.characters = v; n._sync(); } n._kids.forEach(w); }; w(o); } } } } else this._[k] = v; if (this.inInst || this.type === 'INSTANCE') { if (['fills', 'strokes', 'visible', 'paddingRight', 'characters'].includes(k)) rec(this, k, v); } this._sync(k === 'layoutPositioning'); } });
const ownerOf = n => { let c = n; while (c && c.type !== 'COMPONENT') c = c.parent; if (!c) return null; return c.parent && c.parent.type === 'COMPONENT_SET' ? c.parent : c; };
const variantOf = n => { let c = n; while (c && !(c.type === 'COMPONENT' && c.parent && c.parent.type === 'COMPONENT_SET')) c = c.parent; return c; };
const topFrame = n => n.type === 'FRAME' && ['PAGE', 'SECTION'].includes(n.parent.type);
const holds = (f, n) => { let c = n; while (c && c !== f) c = c.parent; return c === f; };
const page = n => { let c = n; while (c && c.type !== 'PAGE') c = c.parent; return c; };
const parse = s => Object.fromEntries(s.split(', ').map(q => { const i = q.indexOf('='); return [q.slice(0, i), q.slice(i + 1)]; }));
const defsOf = m => (m.parent && m.parent.type === 'COMPONENT_SET' ? m.parent : m)._defs;
const copy = (src, inInst) => { const n = new Node(src.type, { name: src.name }); n._ = { ...src._, bound: { ...src._.bound } }; n._refs = src._refs ? { ...src._refs } : null; n._main = src._main; n._props = { ...src._props }; n.inInst = inInst; if (src._ov) n._ov = src._ov.slice(); if (src._pd) n._pd = { ...src._pd }; src._kids.forEach(k => { const c = copy(k, inInst || src.type === 'INSTANCE'); c.parent = n; n._kids.push(c); n.el.appendChild(c.el); }); n._sync(true); n._kids.forEach(k => k._sync(true)); return n; };
const fillInstance = i => { i._kids.forEach(k => k.el.remove()); i._kids = []; i._main._kids.forEach(k => { const c = copy(k, true); c.parent = i; i._kids.push(c); i.el.appendChild(c.el); }); applyProps(i, Object.fromEntries(Object.entries(defsOf(i._main)).map(([k, d]) => [k, k in i._props ? i._props[k] : undefined]).filter(([, v]) => v !== undefined))); i._sync(true); };
const applyProps = (i, ps) => { const w = n => { n._kids.forEach(c => { const r = c._refs; if (r) { if (r.characters in ps) { c._.characters = ps[r.characters]; c._sync(); } if (r.visible in ps) { c._.visible = ps[r.visible]; c._sync(); } if (r.mainComponent in ps) { const g = c.findOne(q => q.name === 'Glyph'); const keep = g && g._.fills; c._main = byId.get(ps[r.mainComponent]); fillInstance(c); const g2 = c.findOne(q => q.name === 'Glyph'); if (g2 && keep) { g2._.fills = keep; g2._sync(); } } } w(c); }); }; w(i); };
const top = document.getElementById('stage');
const root = { children: [], type: 'DOCUMENT' };
const mkPage = name => { const p = new Node('PAGE', { name }); p.el.className = 'page'; top.appendChild(p.el); p._.fills = []; root.children.push(p); p._sync(); p._fs = []; Object.defineProperty(p, 'flowStartingPoints', { get() { return p._fs; }, set(v) { v.forEach(q => { if (!byId.get(q.nodeId)) throw new Error('flow start missing'); }); if (new Set(v.map(q => q.nodeId)).size !== v.length) throw new Error('in set_flowStartingPoints: Found duplicate input nodeIds'); p._fs = v; } }); return p; };
const add = n => { n._attach(figma.currentPage); return n; };
const collIds = ['VariableCollectionId:1:4', 'VariableCollectionId:3:2', 'VariableCollectionId:3:3', 'VariableCollectionId:3:137'];
const styles = { text: [], effect: [] };
const figma = window.figma = M.figma = {
  root, currentPage: null, mixed: Symbol('mixed'), fileKey: undefined,
  async setCurrentPageAsync(p) { figma.currentPage = p; p._loaded = true; },
  async getNodeByIdAsync(id) { return byId.get(id) || (M.alias[id] ? M.alias[id]() : null); },
  async loadFontAsync(f) { const fam = f.family; await document.fonts.load(`${W[f.style] || 400} 16px "${fam}"`, "Aa19₹–+−×"); },
  async listAvailableFontsAsync() { return []; },
  createFrame: () => add(new Node('FRAME', { name: 'Frame' })), createComponent: () => add(new Node('COMPONENT', { name: 'Component' })), createRectangle: () => add(new Node('RECTANGLE', { name: 'Rectangle' })), createEllipse: () => add(new Node('ELLIPSE', { name: 'Ellipse' })),
  createText: () => { const t = new Node('TEXT', { name: 'Text' }); Object.assign(t._, { characters: '', fontName: { family: 'Anek Latin', style: 'Regular' }, fontSize: 12, textAutoResize: 'WIDTH_AND_HEIGHT', sh: 'HUG', sv: 'HUG', fills: [{ type: 'SOLID', color: { r: 0, g: 0, b: 0 } }] }); return add(t); },
  createSection: () => add(new Node('SECTION', { name: 'Section' })), createPage: () => { throw new Error('The Starter plan only comes with 3 pages.'); },
  createAutoLayout: (d, o) => { const f = figma.createFrame(); f.layoutMode = typeof d === 'string' ? d : 'HORIZONTAL'; f.primaryAxisSizingMode = 'AUTO'; f.counterAxisSizingMode = 'AUTO'; Object.assign(f, typeof d === 'object' ? d : o || {}); return f; },
  flatten: (ns, par) => { const t = ns[0]; const v = new Node('VECTOR', { name: 'Vector' }); v._.glyph = t.characters; v._.fills = t.fills; v._attach(par || t.parent); t.remove(); return v; },
  combineAsVariants: (cs, par) => { const s = new Node('COMPONENT_SET', { name: 'Set' }); s._attach(par); const map = {}; cs.forEach(c => { const re = {}; for (const k in c._defs) { const nm = k.split('#')[0]; if (!map[nm]) { map[nm] = k; s._defs[k] = c._defs[k]; } re[k] = map[nm]; } const w = n => { if (n._refs) for (const a in n._refs) n._refs[a] = re[n._refs[a]] || n._refs[a]; n._kids.forEach(w); }; w(c); c._defs = {}; c._attach(s); }); return s; },
  createTextStyle: () => { const s = { id: 'S' + (uid++), name: '' }; byId.set(s.id, s); styles.text.push(s); return s; }, createEffectStyle: () => { const s = { id: 'E' + (uid++), name: '' }; byId.set(s.id, s); styles.effect.push(s); return s; },
  getLocalTextStylesAsync: async () => styles.text.slice(), getLocalEffectStylesAsync: async () => styles.effect.slice(),
  variables: {
    createVariableCollection: name => { const c = { id: collIds.shift() || 'VC' + (uid++), name, modes: [{ name: 'Mode 1', modeId: 'm' + (uid++) }], variableIds: [], renameMode(id, n) { c.modes.find(m => m.modeId === id).name = n; }, addMode() { throw new Error('in addMode: Limited to 1 modes only'); } }; colls.set(c.id, c); return c; },
    getVariableCollectionByIdAsync: async id => colls.get(id) || null, getLocalVariableCollectionsAsync: async () => [...colls.values()],
    createVariable: (name, coll, t) => { const v = { id: 'V' + (uid++), name, resolvedType: t, variableCollectionId: coll.id, values: new Map(), scopes: [], setValueForMode(m, x) { v.values.set(m, x); }, setVariableCodeSyntax() { }, get valuesByMode() { return Object.fromEntries(v.values); } }; vars.set(v.id, v); coll.variableIds.push(v.id); return v; },
    getLocalVariablesAsync: async () => [...vars.values()], getVariableByIdAsync: async id => vars.get(id) || null,
    setBoundVariableForPaint: (p, f, v) => { if (!v) throw new Error('setBoundVariableForPaint: missing variable'); return { ...p, boundVariables: { color: { type: 'VARIABLE_ALIAS', id: v.id } } }; }
  },
  ui: { postMessage: m => (M.onui && M.onui(m)), onmessage: null }, showUI() { }, notify(m) { M.warnings.push('notify: ' + m); }, closePlugin() { }, on() { }, viewport: { scrollAndZoomIntoView() { } }
};
M.mkPage = mkPage; M.vars = vars; M.styles = styles; M.colls = colls;
})();
