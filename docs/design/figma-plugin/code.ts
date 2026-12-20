// Read Money design builder
// Reads a file chosen by you and builds it in the open Figma file. There are two kinds:
// - the design, read-money-design.json. It adds or replaces its own sections, plus small repairs to existing screens.
// - a pack, such as read-money-motion.json. It adds its parts beside the finished screens and replaces only those.

const ID = '6fa09291-4f1c-4488-9143-7ff23d58b213'
const NS = 'readmoney'
const MARK = 'made-by-plugin'
// Layers made by a pack carry its name, and their own ID. Copies and instances take over both, so only the ID tells them apart
const PACK = 'pack'
const PACK_LAYER = 'pack-layer'

// ---- What the design file holds. Short keys keep the file small.
type Change = [path: string, kind: string, value: unknown]
interface Tree {
  t: string; n: string; c?: string; v?: string; ov?: Change[]; wh?: [number, number]
  st?: string; ft?: [string, string, number, number]; al?: string; pr?: string
  l?: string; g?: number; p?: number[]; ca?: string; pa?: string; wr?: number
  r?: string | number[]; w?: number; h?: number; sh?: string; sv?: string
  cl?: number; sc?: number; fx?: string; k?: Tree[]; f?: string; s?: string; sw?: number | number[]
  op?: number; hide?: number; xy?: [number, number]; abs?: number; low?: number; mid?: number; at?: [number, number]; cn?: [string, string]
}
// section is where a pack puts the component on page 3. Without it, the section is named after the pack
interface PartSpec { name: string; section?: string; desc: string; x: number; y: number; wh: [number, number]; set: Tree[] | null; one: Tree | null }
interface SectionSpec { page: string; name: string; extra: number; cols: number; frames: Tree[] }
type LinkSpec = [from: string, path: string, name: string, to: string, how: string, keep: number]
interface Design { format: 'read-money-design'; components: PartSpec[]; sections: SectionSpec[]; links: LinkSpec[]; loading: [string, string][]; flows: [string, string][]; expect: Record<string, string[]> }
type Move = 'instant' | 'fade' | 'tab' | 'screen' | 'sheet' | 'leave' | 'change' | 'draw' | 'pulse'
// delay is in milliseconds. keep holds the scroll position. swap takes the place of the screen before it, so Back does not return there
interface Timing { on: 'click' | 'delay'; delay?: number; move: Move; keep?: boolean; swap?: boolean }
// unique says that no other visible layer on the screen had this name when the pack was drawn
interface PackLink extends Timing { from: string; path: string; name: string; unique?: boolean; to: string | 'BACK' }
interface VariantLink extends Timing { component: string; from: string; to: string }
// A change to a finished component or screen. name guards against a layer that was moved by hand. Added layers belong to the pack
interface Patch { on: string; version?: string; path: string; name: string; set?: [kind: string, value: unknown][]; add?: Tree; at?: number }
// replaces names older packs whose parts this one takes out
interface Pack {
  format: 'read-money-pack'; version: 1; pack: string; needs: string[]; edits: string[]; patches?: Patch[]; replaces?: string[]
  components: PartSpec[]; sections: SectionSpec[]; links: PackLink[]; variantLinks: VariantLink[]
  flows: [string, string][]; expect: Record<string, string[]>
}

// ---- The parts of Figma this plugin uses
interface Colour { r: number; g: number; b: number }
interface PaintLike { type: string; color: Colour; opacity?: number; boundVariables?: { color?: { id: string } } }
interface VarLike { id: string; name: string; variableCollectionId: string; valuesByMode: Record<string, unknown> }
interface StyleLike { id: string; name: string; fontName: unknown; fontSize: number; lineHeight: unknown }
interface Box { x: number; y: number; width: number; height: number }
interface PropLike { type: string }
interface TransitionLike { type: string; direction?: string; matchLayers?: boolean; easing: { type: string }; duration: number }
interface ActionLike { type: string; destinationId?: string; navigation?: string; transition?: TransitionLike | null; preserveScrollPosition?: boolean }
interface ReactionLike { trigger: { type: string; timeout?: number } | null; actions?: readonly ActionLike[] }
interface Layer {
  id: string; name: string; type: string; visible: boolean; parent: Layer | null; children?: readonly Layer[]
  x: number; y: number; readonly width: number; readonly height: number; opacity: number; absoluteBoundingBox: Box | null
  fills: PaintLike[]; strokes: PaintLike[]; strokeAlign: string; strokeWeight: number; dashPattern: number[]; cornerRadius: number
  strokeTopWeight: number; strokeRightWeight: number; strokeBottomWeight: number; strokeLeftWeight: number
  topLeftRadius: number; topRightRadius: number; bottomRightRadius: number; bottomLeftRadius: number
  layoutMode?: string; layoutWrap: string; itemSpacing: number; counterAxisSpacing: number; minWidth: number
  paddingTop: number; paddingRight: number; paddingBottom: number; paddingLeft: number
  counterAxisAlignItems: string; primaryAxisAlignItems: string; layoutPositioning: string; layoutSizingHorizontal: string; layoutSizingVertical: string
  clipsContent: boolean; overflowDirection: string; constraints: { horizontal: string; vertical: string }; description: string
  characters: string; fontName: unknown; fontSize: number; lineHeight: unknown; textAlignHorizontal: string; textAutoResize: string
  componentProperties: Record<string, PropLike>; componentPropertyReferences: Record<string, string> | null; reactions: readonly ReactionLike[]
  flowStartingPoints: readonly { nodeId: string; name: string }[]
  appendChild(child: Layer): void; insertChild(index: number, child: Layer): void; remove(): void; resize(w: number, h: number): void; resizeWithoutConstraints(w: number, h: number): void
  findOne(test: (n: Layer) => boolean): Layer | null; findAll(test: (n: Layer) => boolean): Layer[]; findAllWithCriteria(o: { types?: string[]; sharedPluginData?: { namespace: string; keys: string[] } }): Layer[]
  createInstance(): Layer; setProperties(p: Record<string, unknown>): void; addComponentProperty(name: string, type: string, value: string): string
  setBoundVariable(field: string, v: VarLike): void; setReactionsAsync(r: ReactionLike[]): Promise<void>
  setTextStyleIdAsync(id: string): Promise<void>; setEffectStyleIdAsync(id: string): Promise<void>; loadAsync(): Promise<void>
  getSharedPluginData(ns: string, key: string): string; setSharedPluginData(ns: string, key: string, value: string): void
  setRelaunchData(data: Record<string, string>): void; exportAsync(o: unknown): Promise<Uint8Array>
}
interface Api {
  root: Layer; ui: { postMessage(m: unknown): void; onmessage: unknown }
  variables: { getLocalVariablesAsync(): Promise<VarLike[]>; getLocalVariableCollectionsAsync(): Promise<{ id: string; name: string }[]>; setBoundVariableForPaint(p: PaintLike, field: string, v: VarLike): PaintLike }
  viewport: { scrollAndZoomIntoView(n: Layer[]): void }
  getLocalTextStylesAsync(): Promise<StyleLike[]>; getLocalEffectStylesAsync(): Promise<StyleLike[]>
  loadFontAsync(f: { family: string; style: string }): Promise<void>; setCurrentPageAsync(p: Layer): Promise<void>; saveVersionHistoryAsync(title: string): Promise<unknown>
  createFrame(): Layer; createComponent(): Layer; createText(): Layer; createRectangle(): Layer; createEllipse(): Layer; createSection(): Layer
  combineAsVariants(n: Layer[], parent: Layer): Layer; showUI(html: string, o: { width: number; height: number }): void
}
const api = figma as unknown as Api

interface Report { steps: { name: string; ok: boolean; error?: string; where?: string }[]; notes: string[]; missing: string[]; links: number; selfLinks: number; variantLinks: number; patches: number; tapAreas: number; skipped: number; linkError: string; screens: number; blackIcons: number; tooWide: string[]; textDiffers: Record<string, { missing: string[]; extra: string[] }> }
const emptyReport = (): Report => ({ steps: [], notes: [], missing: [], links: 0, selfLinks: 0, variantLinks: 0, patches: 0, tapAreas: 0, skipped: 0, linkError: '', screens: 0, blackIcons: 0, tooWide: [], textDiffers: {} })

let light: Record<string, VarLike> = {}
let dark: Record<string, VarLike> = {}
let varById: Record<string, VarLike> = {}
let textStyles: Record<string, StyleLike> = {}
let effectStyles: Record<string, StyleLike> = {}
let parts: Record<string, Layer> = {}
let screens: Record<string, Layer> = {}
let pending: (() => Promise<void>)[] = []
let docs: Layer, lib: Layer, app: Layer
let chosen: Design | Pack | null = null
// The name of the pack being built, or nothing while the original design is built
let packId = ''
let report = emptyReport()
let busy = false

const say = (type: string, data: Record<string, unknown> = {}): void => api.ui.postMessage({ type, ...data })
const note = (text: string): void => { if (report.notes.length < 60) report.notes.push(text) }
const why = (e: unknown): string => (e instanceof Error ? e.message : String(e))
const kids = (n: Layer): readonly Layer[] => ('children' in n ? n.children ?? [] : [])
const need = <T>(value: T | null | undefined, message: string): T => { if (value === null || value === undefined) throw new Error(message); return value }
const sectionsOf = (page: Layer): Layer[] => kids(page).filter(s => s.type === 'SECTION')
const packLayers = (): Layer[] => [docs, lib, app].reduce<Layer[]>((found, p) => found.concat(p.findAllWithCriteria({ sharedPluginData: { namespace: NS, keys: [PACK] } })), [])
// Made by the pack that is being built, and not a copy someone placed by hand
const madeBy = (n: Layer, id: string): boolean => id !== '' && n.getSharedPluginData(NS, PACK) === id && n.getSharedPluginData(NS, PACK_LAYER) === n.id
const isOwn = (n: Layer): boolean => madeBy(n, packId)
// A pack signs each layer the moment it exists, so a run that fails leaves nothing the next one cannot find
function signed(n: Layer): Layer {
  if (packId) {
    n.setSharedPluginData(NS, PACK, packId)
    n.setSharedPluginData(NS, PACK_LAYER, n.id)
  }
  return n
}

async function settle(): Promise<void> {
  const work = pending
  pending = []
  for (let i = 0; i < work.length; i += 100) await Promise.all(work.slice(i, i + 100).map(f => f()))
}

// Figma may never answer, so nothing waits for it forever
const within = <T>(work: Promise<T>, seconds: number, message: string): Promise<T> => new Promise((resolve, reject) => {
  const timer = setTimeout(() => reject(new Error(message)), seconds * 1000)
  work.then(x => { clearTimeout(timer); resolve(x) }, e => { clearTimeout(timer); reject(e) })
})

// ---- Colours always carry their real value as well as the link
function rgb(v: VarLike): Colour {
  let x = v
  for (let i = 0; i < 6; i++) {
    const value = Object.values(x.valuesByMode)[0] as { type?: string; id?: string } & Colour
    if (value.type === 'VARIABLE_ALIAS' && value.id) x = need(varById[value.id], 'A colour link is broken')
    else return value
  }
  return { r: 0, g: 0, b: 0 }
}
function paintOf(v: VarLike, opacity?: number): PaintLike {
  const c = rgb(v)
  const p = api.variables.setBoundVariableForPaint({ type: 'SOLID', color: { r: c.r, g: c.g, b: c.b } }, 'color', v)
  return opacity === undefined ? p : { ...p, opacity }
}
function paints(code: unknown): PaintLike[] {
  if (typeof code !== 'string') return []
  const [set, name, opacity] = code.split(':')
  const v = need((set === 'D' ? dark : light)[name], 'No colour called ' + name)
  return [paintOf(v, opacity === undefined ? undefined : Number(opacity))]
}
function setProps(i: Layer, props: Record<string, unknown>): void {
  const now = i.componentProperties
  const set: Record<string, unknown> = {}
  for (const k of Object.keys(props)) {
    const key = need(Object.keys(now).find(x => x === k || x.startsWith(k + '#')), i.name + ' has no property ' + k)
    set[key] = now[key].type === 'INSTANCE_SWAP' ? need(parts[String(props[k])], 'No component called ' + String(props[k])).id : props[k]
  }
  i.setProperties(set)
}
function layerAt(start: Layer, path: string): Layer | undefined {
  let n: Layer | undefined = start
  if (path !== '') for (const i of path.split('.')) n = n ? kids(n)[Number(i)] : undefined
  return n
}
function change(root: Layer, [path, kind, value]: Change): void {
  const n = need(layerAt(root, path), 'a layer is missing')
  if (kind === 'p') setProps(n, value as Record<string, unknown>)
  else if (kind === 'f') n.fills = paints(value)
  else if (kind === 's') n.strokes = paints(value)
  else if (kind === 'v') n.visible = value === true
  else if (kind === 'r') n.paddingRight = Number(value)
  else if (kind === 'c') n.characters = String(value)
  else if (kind === 'n') n.name = String(value)
  else if (kind === 'o') n.opacity = Number(value)
  else if (kind === 'xy') [n.x, n.y] = value as [number, number]
  else if (kind === 'wh') n.resize(...(value as [number, number]))
  else throw new Error('this plugin does not know the change ' + kind)
}

// ---- One layer, then the layers inside it
function makeInstance(t: Tree, par: Layer): Layer {
  const c = need(parts[t.c ?? ''], 'No component called ' + t.c)
  const base = t.v ? need(kids(c).find(x => x.name === t.v), t.c + ' has no version ' + t.v) : c
  const n = signed(base.createInstance())
  par.appendChild(n)
  n.name = t.n
  if (t.abs) n.layoutPositioning = 'ABSOLUTE'
  if (t.wh) {
    const across = n.layoutSizingHorizontal
    const down = n.layoutSizingVertical
    n.resize(t.wh[0], t.wh[1])
    if (across === 'HUG' && !t.sh) n.layoutSizingHorizontal = across
    if (down === 'HUG' && !t.sv) n.layoutSizingVertical = down
  }
  if (t.sh) n.layoutSizingHorizontal = t.sh
  if (t.sv) n.layoutSizingVertical = t.sv
  for (const o of t.ov ?? []) {
    try { change(n, o) } catch (e) { report.skipped++; note(t.n + ', ' + o[1] + ' at ' + o[0] + ': ' + why(e)) }
  }
  return n
}
function makeText(t: Tree, par: Layer, refs: [Layer, string][]): Layer {
  const n = signed(api.createText())
  par.appendChild(n)
  n.name = t.n
  const own = t.ft ?? ['Anek Latin', 'Regular', 14, 20]
  const s = t.st ? need(textStyles[t.st], 'No text style called ' + t.st) : null
  n.fontName = s ? s.fontName : { family: own[0], style: own[1] }
  n.fontSize = s ? s.fontSize : own[2]
  n.lineHeight = s ? s.lineHeight : { unit: 'PIXELS', value: own[3] }
  n.characters = t.c ?? ''
  if (t.al) n.textAlignHorizontal = t.al
  if (t.w !== undefined) { n.resize(t.w, Math.max(1, n.height)); n.textAutoResize = 'HEIGHT' }
  else if (t.sh === 'FILL') { n.textAutoResize = 'HEIGHT'; n.layoutSizingHorizontal = 'FILL' }
  if (s) pending.push(() => n.setTextStyleIdAsync(s.id))
  if (t.pr) refs.push([n, t.pr])
  return n
}
function makeBox(t: Tree, par: Layer, refs: [Layer, string][]): Layer {
  const n = signed(t.t === 'C' ? api.createComponent() : t.t === 'R' ? api.createRectangle() : t.t === 'E' ? api.createEllipse() : api.createFrame())
  par.appendChild(n)
  n.name = t.n
  if (t.abs) n.layoutPositioning = 'ABSOLUTE'
  if (t.l) {
    n.layoutMode = t.l === 'V' ? 'VERTICAL' : 'HORIZONTAL'
    if (t.wr !== undefined) { n.layoutWrap = 'WRAP'; n.counterAxisSpacing = t.wr }
    const pad = t.p ?? [0, 0, 0, 0]
    const space = (field: 'itemSpacing' | 'paddingTop' | 'paddingRight' | 'paddingBottom' | 'paddingLeft', value: number): void => {
      const v = light['space/' + value]
      if (v) n.setBoundVariable(field, v)
      else n[field] = value
    }
    space('itemSpacing', t.g ?? 0)
    space('paddingTop', pad[0])
    space('paddingRight', pad[1])
    space('paddingBottom', pad[2])
    space('paddingLeft', pad[3])
    n.counterAxisAlignItems = t.ca ?? 'MIN'
    n.primaryAxisAlignItems = t.pa ?? 'MIN'
  }
  if (typeof t.r === 'string') {
    const v = need(light['corner/' + t.r], 'No corner called ' + t.r)
    for (const k of ['topLeftRadius', 'topRightRadius', 'bottomRightRadius', 'bottomLeftRadius']) n.setBoundVariable(k, v)
  } else if (t.r) {
    n.topLeftRadius = t.r[0]
    n.topRightRadius = t.r[1]
    n.bottomRightRadius = t.r[2]
    n.bottomLeftRadius = t.r[3]
  }
  if (t.w !== undefined || t.h !== undefined) n.resize(Math.max(0.01, t.w ?? n.width), Math.max(0.01, t.h ?? n.height))
  if (t.l) {
    n.layoutSizingHorizontal = t.sh ?? 'HUG'
    n.layoutSizingVertical = t.sv ?? 'HUG'
  } else {
    if (t.sh === 'FILL') n.layoutSizingHorizontal = 'FILL'
    if (t.sv === 'FILL') n.layoutSizingVertical = 'FILL'
  }
  if (t.t === 'F' || t.t === 'C') {
    n.clipsContent = Boolean(t.cl)
    if (t.sc) n.overflowDirection = 'VERTICAL'
  }
  if (t.fx) { const fx = need(effectStyles[t.fx], 'No shadow called ' + t.fx); pending.push(() => n.setEffectStyleIdAsync(fx.id)) }
  for (const k of t.k ?? []) make(k, n, refs)
  return n
}
function make(t: Tree, par: Layer, refs: [Layer, string][] = []): Layer {
  const n = t.t === 'I' ? makeInstance(t, par) : t.t === 'T' ? makeText(t, par, refs) : makeBox(t, par, refs)
  if (t.t !== 'I') {
    n.fills = paints(t.f)
    if (t.s) {
      n.strokes = paints(t.s)
      n.strokeAlign = 'INSIDE'
      if (Array.isArray(t.sw)) {
        n.strokeTopWeight = t.sw[0]
        n.strokeRightWeight = t.sw[1]
        n.strokeBottomWeight = t.sw[2]
        n.strokeLeftWeight = t.sw[3]
      } else n.strokeWeight = t.sw ?? 1
    }
  }
  if (t.op !== undefined) n.opacity = t.op
  if (t.cn) n.constraints = { horizontal: t.cn[0], vertical: t.cn[1] }
  if (t.hide) n.visible = false
  if (t.xy) {
    n.x = t.xy[0]
    n.y = t.low !== undefined ? par.height - n.height - t.low : t.mid ? Math.round((par.height - n.height) / 2) : t.xy[1]
  }
  return n
}

// ---- Steps
function findParts(): void {
  parts = {}
  for (const c of lib.findAllWithCriteria({ types: ['COMPONENT', 'COMPONENT_SET'] })) if (c.parent?.type !== 'COMPONENT_SET') parts[c.name] = c
}
function findScreens(): void {
  screens = {}
  for (const s of sectionsOf(app)) for (const f of kids(s)) screens[f.name] = f
}
// Nothing in the file has been changed yet when one of these stops the run
async function checkPack(p: Pack, pages: readonly Layer[]): Promise<void> {
  const unknown = p.edits.filter(e => !Object.keys(EDITS).includes(e))
  if (unknown.length) throw new Error('This plugin is too old for the pack. It does not know: ' + unknown.join(', ') + '.')
  for (const page of pages.slice(0, 3)) await page.loadAsync()
  parts = {}
  screens = {}
  if (lib) findParts()
  if (app) findScreens()
  const missing = p.needs.filter(n => !Object.keys(parts).includes(n) && !Object.keys(screens).includes(n))
  if (missing.length) throw new Error('Nothing was changed, because this file does not have: ' + missing.join(', ') + '. Open “Read Money – App Design” with the original design finished, and run the plugin there.')
}
async function openFile(d: Design | Pack): Promise<void> {
  const pages = kids(api.root)
  docs = pages[0]
  lib = pages[1]
  app = pages[2]
  if (d.format === 'read-money-pack') await checkPack(d, pages)
  if (pages.length < 3) throw new Error('Open “Read Money – App Design” and run the plugin there.')
  for (const p of [docs, lib, app]) await p.loadAsync()
  await api.setCurrentPageAsync(app)
  const collections = await api.variables.getLocalVariableCollectionsAsync()
  const night = need(collections.find(c => c.name === 'Color Dark'), 'The colour sets are missing. Open “Read Money – App Design” and run the plugin there.')
  light = {}
  dark = {}
  varById = {}
  for (const v of await api.variables.getLocalVariablesAsync()) {
    varById[v.id] = v
    if (v.variableCollectionId === night.id) dark[v.name] = v
    else light[v.name] = v
  }
  textStyles = {}
  for (const s of await api.getLocalTextStylesAsync()) textStyles[s.name] = s
  effectStyles = {}
  for (const s of await api.getLocalEffectStylesAsync()) effectStyles[s.name] = s
  findParts()
  for (const n of ['Button', 'Transaction row', 'Source row', 'Month strip', 'Navigation bar']) need(parts[n], 'The component “' + n + '” is missing from page 3.')
  for (const n of ['4.1 Home', '4.2 Transactions']) need(kids(app).find(s => s.name === n), 'The section “' + n + '” is missing from the screens page.')
  if (d.format === 'read-money-design' && packLayers().length) throw new Error('This file already has motion or tablet screens. Building the original design again would break their links.')
  const fonts = [['Anek Latin', 'SemiBold'], ['Anek Latin', 'Medium'], ['Anek Latin', 'Regular'], ['Noto Sans', 'SemiBold'], ['Noto Sans', 'Medium']]
  await within(Promise.all(fonts.map(([family, style]) => api.loadFontAsync({ family, style }))), 60, 'The fonts did not load within a minute. Check the connection and run the plugin again.')
}
async function clearOwn(): Promise<void> {
  for (const p of [docs, app]) for (const s of sectionsOf(p)) {
    if (s.getSharedPluginData(NS, MARK)) s.remove()
    else for (const f of [...kids(s)]) if (f.getSharedPluginData(NS, MARK)) f.remove()
  }
  findScreens()
}
const insideInstance = (n: Layer): boolean => { for (let c = n.parent; c; c = c.parent) if (c.type === 'INSTANCE') return true; return false }
async function clearPack(p: Pack): Promise<void> {
  const gone = [packId, ...(p.replaces ?? [])]
  const own = packLayers().filter(n => gone.some(id => madeBy(n, id)))
  const layers = own.filter(n => n.type !== 'SECTION')
  const ids = new Set(layers.map(n => n.id))
  app.flowStartingPoints = app.flowStartingPoints.filter(f => !ids.has(f.nodeId))
  // A layer goes together with the one that holds it, also when a group made by hand sits between them
  const goesAlong = (n: Layer): boolean => { for (let c = n.parent; c; c = c.parent) if (ids.has(c.id)) return true; return false }
  for (const n of layers.filter(n => !goesAlong(n))) n.remove()
  // A section stays while it holds something this pack did not make. Inner ones go first
  for (const s of own.filter(n => n.type === 'SECTION').reverse()) if (!kids(s).length) s.remove()
  findParts()
  findScreens()
}
// Every patch sets fixed values, and what it adds was cleared before, so running it again gives the same result
async function patchAll(patches: Patch[]): Promise<void> {
  for (const c of patches) {
    const label = [c.on, c.version, c.name].filter(Boolean).join(' > ')
    try {
      const whole = need(parts[c.on] ?? screens[c.on], 'it is not in this file')
      const root = c.version ? need(kids(whole).find(v => v.name === c.version), 'it has no such version') : whole
      const n = need(layerAt(root, c.path), 'the layer is not where it was')
      // A patch that renames the layer finds the new name when it runs again
      if (n.name !== c.name && !c.set?.some(([kind, value]) => kind === 'n' && value === n.name)) throw new Error('the layer is not where it was. “' + n.name + '” is there instead')
      for (const [kind, value] of c.set ?? []) change(n, ['', kind, value])
      if (c.add) {
        const added = make(c.add, n)
        if (c.at !== undefined) n.insertChild(c.at, added)
      }
      await settle()
      report.patches++
    } catch (e) { report.missing.push('Change to ' + label + ': ' + why(e)) }
  }
}
// Changes to finished parts that a pack can ask for by name. Each can be run again without harm
const EDITS: Record<string, () => Promise<void>> = {
  'remove-empty-tap-areas': async () => {
    const empty = app.findAllWithCriteria({ types: ['FRAME'] }).filter(n => n.name.startsWith('Tap area, ') && !n.reactions.length && !kids(n).length && !n.fills.length && !insideInstance(n))
    for (const n of empty) n.remove()
    note('Empty tap areas removed: ' + empty.length)
  }
}
function makePart(t: Tree): Layer {
  const refs: [Layer, string][] = []
  const n = make(t, lib, refs)
  for (const [text, name] of refs) text.componentPropertyReferences = { characters: n.addComponentProperty(name, 'TEXT', text.characters) }
  return n
}
async function buildPart(c: PartSpec, sec: Layer): Promise<void> {
  let n: Layer
  if (c.set) {
    const specs = c.set
    const versions = specs.map(makePart)
    await settle()
    n = signed(api.combineAsVariants(versions, lib))
    n.name = c.name
    versions.forEach((v, i) => { const spot = specs[i].at ?? [0, 0]; v.x = spot[0]; v.y = spot[1] })
    n.resizeWithoutConstraints(c.wh[0], c.wh[1])
    n.fills = paints('L:bg/page')
    n.strokes = paints('L:border/rule')
    n.strokeWeight = 1
    n.dashPattern = [4, 4]
    n.cornerRadius = 8
  } else n = makePart(need(c.one, c.name + ' is empty'))
  n.description = c.desc
  sec.appendChild(n)
  n.x = c.x
  n.y = c.y
  parts[c.name] = n
}
// Charts shrink and grow with the screen
function stretchCharts(components: Layer[]): void {
  for (const c of components) if (c.layoutMode === 'NONE') for (const k of kids(c)) k.constraints = { horizontal: 'SCALE', vertical: 'MIN' }
}
async function buildPackParts(p: Pack): Promise<void> {
  await api.setCurrentPageAsync(lib)
  for (const c of p.components) {
    const name = c.section ?? packId[0].toUpperCase() + packId.slice(1) + ' components'
    const sec = sectionsOf(lib).find(s => s.name === name) ?? newSection(lib, name)
    await buildPart(c, sec)
    const all = kids(sec)
    grow(sec, Math.max(...all.map(k => k.x + k.width + 40)), Math.max(...all.map(k => k.y + k.height + 40)))
  }
  stretchCharts(lib.findAllWithCriteria({ types: ['COMPONENT'] }).filter(isOwn))
}
async function buildParts(d: Design): Promise<void> {
  await api.setCurrentPageAsync(lib)
  // Rows stretch with the screen
  for (const name of ['Source row', 'Category row']) for (const version of kids(parts[name])) {
    const content = kids(version).find(k => k.name === 'Content')
    if (!content) continue
    content.layoutSizingHorizontal = 'FILL'
    for (const k of kids(content)) {
      if (k.type === 'INSTANCE') continue
      if (k.type === 'TEXT') k.textAutoResize = 'HEIGHT'
      k.layoutSizingHorizontal = 'FILL'
      for (const q of kids(k)) if (/track$/.test(q.name)) q.layoutSizingHorizontal = 'FILL'
    }
  }
  // Text buttons are at least 48 wide to tap
  for (const name of ['Sheet header', 'Section header']) {
    const a = parts[name].findOne(k => k.name === 'Action area')
    if (a) { a.minWidth = 48; a.primaryAxisAlignItems = 'MAX' }
  }
  const old = sectionsOf(lib).find(s => s.name === 'More components')
  if (old) old.remove()
  const sec = newSection(lib, 'More components')
  sec.x = 5440
  sec.y = 0
  for (const c of d.components) await buildPart(c, sec)
  sec.resizeWithoutConstraints(880, 520)
  for (const s of sectionsOf(lib)) if (s.name === 'Charts with sample data' || s.name === 'More components') stretchCharts(s.findAllWithCriteria({ types: ['COMPONENT'] }))
  // Switches really switch in the prototype
  for (const name of ['Switch', 'List item']) {
    const on = kids(parts[name]).find(v => /(=|Switch )on$/i.test(v.name))
    const off = kids(parts[name]).find(v => /(=|Switch )off$/i.test(v.name))
    if (on && off) for (const [a, b] of [[on, off], [off, on]]) await a.setReactionsAsync([{ trigger: { type: 'ON_CLICK' }, actions: [{ type: 'NODE', destinationId: b.id, navigation: 'CHANGE_TO', transition: { type: 'SMART_ANIMATE', easing: { type: 'EASE_OUT' }, duration: 0.15 } }] }])
  }
}
function newSection(page: Layer, name: string): Layer {
  const s = signed(api.createSection())
  if (!packId) s.setSharedPluginData(NS, MARK, '1')
  page.appendChild(s)
  s.name = name
  return s
}
// A section that this run did not make never gets smaller
function grow(s: Layer, w: number, h: number): void {
  const keep = packId !== '' && !isOwn(s)
  s.resizeWithoutConstraints(keep ? Math.max(w, s.width) : w, keep ? Math.max(h, s.height) : h)
}
// Places k in rows, to the right of anything else in the section
function grid(s: Layer, cols: number, k: readonly Layer[] = kids(s)): void {
  const ids = new Set(k.map(f => f.id))
  const others = kids(s).filter(f => !ids.has(f.id))
  const left = Math.max(48, ...others.map(f => f.x + f.width + 64))
  let y = 80
  let w = 600
  for (let r = 0; r * cols < k.length; r++) {
    let x = left
    let h = 0
    for (const f of k.slice(r * cols, r * cols + cols)) {
      f.x = x
      f.y = y
      x += f.width + 64
      h = Math.max(h, f.height)
      w = Math.max(w, x - 16)
    }
    y += h + 80
  }
  grow(s, w, Math.max(y, ...others.map(f => f.y + f.height + 80)))
}
async function buildSection(d: SectionSpec): Promise<void> {
  const page = d.page === 'app' ? app : docs
  await api.setCurrentPageAsync(page)
  const s = sectionsOf(page).find(x => x.name === d.name && (d.extra || isOwn(x))) ?? newSection(page, d.name)
  const made: Layer[] = []
  for (const t of d.frames) {
    const n = make(t, s)
    if (d.extra && !packId) n.setSharedPluginData(NS, MARK, '1')
    if (d.page === 'app') screens[n.name] = n
    await settle()
    made.push(n)
    say('detail', { text: d.name + ': ' + made.length + ' of ' + d.frames.length })
  }
  // A pack leaves the screens it did not make where they are
  grid(s, d.cols, packId ? made : kids(s))
}
async function repair(): Promise<void> {
  for (const name of ['Transactions, Groceries', 'Transactions, HDFC Bank', 'Transactions, app not known']) {
    const row = screens[name]?.findOne(x => x.name === 'Result summary')
    const t = row ? kids(row)[0] : undefined
    if (t && t.type === 'TEXT' && !/December/.test(t.characters)) t.characters = t.characters + ', 1–15 December'
  }
  let fixed = 0
  for (const s of sectionsOf(app)) {
    if (/^4\.[12] /.test(s.name)) for (const r of s.findAllWithCriteria({ types: ['INSTANCE'] })) {
      const g = r.name === 'Category icon' ? r.findOne(q => q.name === 'Glyph') : null
      if (!g || !r.parent) continue
      const amount = r.parent.findOne(q => q.name === 'Amount' && q.type === 'TEXT')
      const moved = r.parent.findOne(q => q.name === 'Detail' && q.type === 'TEXT' && /Not spending/.test(q.characters))
      g.fills = paints(moved ? 'L:text/secondary' : amount && amount.characters.startsWith('+') ? 'L:text/in' : 'L:text/ink')
      fixed++
    }
    for (const g of s.findAllWithCriteria({ types: ['VECTOR'] })) {
      const q = g.name === 'Glyph' && Array.isArray(g.fills) ? g.fills[0] : undefined
      if (!q || q.type !== 'SOLID' || q.color.r + q.color.g + q.color.b > 0) continue
      const v = varById[q.boundVariables?.color?.id ?? '']
      g.fills = v ? [paintOf(v)] : paints('L:text/ink')
      fixed++
    }
  }
  note('Icons given their colour: ' + fixed)
}
const EASE = { type: 'EASE_OUT' }
const MOVES: Record<Move, TransitionLike | null> = {
  instant: null,
  fade: { type: 'DISSOLVE', easing: EASE, duration: 0.15 },
  tab: { type: 'SMART_ANIMATE', easing: EASE, duration: 0.25 },
  sheet: { type: 'SMART_ANIMATE', easing: EASE, duration: 0.25 },
  change: { type: 'SMART_ANIMATE', easing: EASE, duration: 0.25 },
  leave: { type: 'SMART_ANIMATE', easing: { type: 'EASE_IN' }, duration: 0.2 },
  screen: { type: 'MOVE_IN', direction: 'LEFT', matchLayers: false, easing: EASE, duration: 0.3 },
  draw: { type: 'SMART_ANIMATE', easing: EASE, duration: 0.4 },
  // Only for skeletons and progress, which move slowly until the content is there
  pulse: { type: 'SMART_ANIMATE', easing: { type: 'EASE_IN_AND_OUT' }, duration: 1.2 }
}
// The original design names its moves in its own way
const DESIGN_MOVES: Record<string, Move> = { tab: 'fade', push: 'screen', change: 'change' }
function reactionsFor(l: Timing, target: Layer | null, navigation = 'NAVIGATE'): ReactionLike[] {
  // Figma counts a delay in seconds
  const trigger = l.on === 'click' ? { type: 'ON_CLICK' } : { type: 'AFTER_TIMEOUT', timeout: (l.delay ?? 0) / 1000 }
  if (!target) return [{ trigger, actions: [{ type: 'BACK' }] }]
  const action: ActionLike = { type: 'NODE', destinationId: target.id, navigation, transition: MOVES[l.move] }
  if (navigation === 'NAVIGATE') action.preserveScrollPosition = l.keep === true
  return [{ trigger, actions: [action] }]
}
// Figma may round a time a little. Half a millisecond still tells 1 ms from none
const sameTime = (p = 0, q = 0): boolean => Math.abs(p - q) < 0.0005
function sameMove(p: TransitionLike | null | undefined, q: TransitionLike | null | undefined): boolean {
  if (!p || !q) return !p && !q
  return p.type === q.type && p.easing.type === q.easing.type && sameTime(p.duration, q.duration)
}
function sameAction(p: ActionLike, q: ActionLike): boolean {
  if (p.type !== 'NODE' || q.type !== 'NODE') return p.type === q.type
  return p.destinationId === q.destinationId && p.navigation === q.navigation && sameMove(p.transition, q.transition)
}
// Figma can change or ignore a link without an error, and then an older link may still be there
async function store(n: Layer, reactions: ReactionLike[]): Promise<void> {
  await n.setReactionsAsync(reactions)
  const [{ trigger, actions = [] }] = reactions
  const kept = n.reactions.some(r => r.trigger?.type === trigger?.type && sameTime(r.trigger?.timeout, trigger?.timeout) && r.actions?.some(a => sameAction(a, actions[0])))
  if (!kept) throw new Error('Figma did not store the link as asked. It has ' + JSON.stringify(n.reactions).slice(0, 300))
}
async function tapArea(screen: Layer, n: Layer, reactions: ReactionLike[]): Promise<void> {
  // Some layers inside a component do not accept a link, so a clear tap area goes on top
  let top = n
  for (let c = n.parent; c && c.id !== screen.id; c = c.parent) if (c.type === 'INSTANCE') top = c
  const home = need(top.parent, 'no place for a tap area')
  const a = need(n.absoluteBoundingBox, 'the layer is hidden')
  const b = need(home.absoluteBoundingBox, 'the screen is hidden')
  const name = 'Tap area, ' + n.name
  const near = (p: number, q: number): boolean => Math.abs(p - q) < 1
  // A pack gives the new link to the tap area that is already there
  const old = packId ? kids(home).find(k => k.name === name && near(k.x, a.x - b.x) && near(k.y, a.y - b.y)) : undefined
  const r = old ?? signed(api.createFrame())
  if (!old) {
    home.appendChild(r)
    r.name = name
    r.fills = []
  }
  r.resize(Math.max(1, a.width), Math.max(1, a.height))
  if (home.layoutMode && home.layoutMode !== 'NONE') r.layoutPositioning = 'ABSOLUTE'
  r.x = a.x - b.x
  r.y = a.y - b.y
  try { await store(r, reactions) } catch (e) {
    if (!old) r.remove()
    throw e
  }
  report.tapAreas++
}
// The layer a link starts from. When another layer is at its place, a pack uses the name only if that leaves no doubt:
// after a layer is renamed by hand, the one match that is left can be a different layer that always had the same name
function layerFor(screen: Layer, { path, name, unique }: PackLink): Layer {
  const exact = layerAt(screen, path)
  if (exact && exact.name === name) return exact
  // A new or moved layer beside it only changes its place among the same neighbours
  const beside = path === '' ? [] : kids(layerAt(screen, path.split('.').slice(0, -1).join('.')) ?? screen).filter(k => k.name === name)
  if (packId && beside.length === 1) return beside[0]
  if (!packId) return need(screen.findOne(x => x.name === name && x.visible), 'no visible layer has this name')
  const shown = (n: Layer): boolean => { for (let c: Layer | null = n; c && c.id !== screen.id; c = c.parent) if (!c.visible) return false; return true }
  const named = screen.findAll(x => x.name === name && shown(x))
  if (named.length !== 1) throw new Error('the layer is not where it was, and ' + (named.length ? named.length + ' visible layers have' : 'no visible layer has') + ' this name')
  if (path !== '' && !unique) throw new Error('the layer is not where it was, and another layer may have had this name too')
  return named[0]
}
async function linkAll(links: PackLink[]): Promise<void> {
  for (const l of links) {
    const { from, name, to } = l
    const f = screens[from]
    const target = to === 'BACK' ? null : screens[to]
    if (!f || target === undefined) { report.missing.push(from + ' > ' + name + ' > ' + to); continue }
    // Figma does not store a link to the screen the layer is on
    if (target && target.id === f.id) { report.selfLinks++; continue }
    try {
      const n = layerFor(f, l)
      // A screen that moves on by itself must not be in the history, or Back would lead into it again
      const reactions = reactionsFor(l, target, packId && (l.swap || l.on === 'delay') ? 'SWAP' : 'NAVIGATE')
      try { await store(n, reactions) } catch (e) {
        report.linkError = why(e)
        // A delay starts from the screen itself, so a tap area cannot stand in for it
        if (l.on === 'delay') throw e
        await tapArea(f, n, reactions)
      }
    } catch (e) { report.missing.push(from + ' > ' + name + ': ' + why(e)); continue }
    report.links++
    if (report.links % 40 === 0) say('detail', { text: 'Links: ' + report.links + ' of ' + links.length })
  }
}
const flowsOf = (d: Design | Pack): { nodeId: string; name: string }[] => d.flows.filter(f => screens[f[1]]).map(f => ({ nodeId: screens[f[1]].id, name: f[0] }))
async function link(d: Design): Promise<void> {
  await linkAll(d.links.map(([from, path, name, to, how, keep]): PackLink => ({ from, path, name, on: 'click', to: how === 'back' ? 'BACK' : to, move: DESIGN_MOVES[how], keep: keep === 1 })))
  for (const [a, b] of d.loading) if (screens[a] && screens[b]) await screens[a].setReactionsAsync(reactionsFor({ on: 'delay', delay: 800, move: 'fade' }, screens[b]))
  app.flowStartingPoints = flowsOf(d)
}
async function linkPack(p: Pack): Promise<void> {
  // Figma adds a start point of its own to a screen that gets its first link, so the ones from before are kept aside
  const before = app.flowStartingPoints.slice()
  await linkAll(p.links)
  for (const l of p.variantLinks) {
    const label = l.component + ', ' + l.from + ' > ' + l.to
    const versions = parts[l.component] ? kids(parts[l.component]) : []
    const a = versions.find(v => v.name === l.from)
    const b = versions.find(v => v.name === l.to)
    if (!a || !b) { report.missing.push(label); continue }
    try {
      await store(a, reactionsFor(l, b, 'CHANGE_TO'))
      report.variantLinks++
    } catch (e) { report.missing.push(label + ': ' + why(e)) }
  }
  const flows = flowsOf(p)
  app.flowStartingPoints = [...before.filter(f => !flows.some(g => g.name === f.name || g.nodeId === f.nodeId)), ...flows]
}
function stack(sections: Layer[], top: number): void {
  const order = (s: Layer): string => s.name.replace(/\d+/g, x => x.padStart(3, '0'))
  let y = top
  for (const s of sections.sort((a, b) => (order(a) < order(b) ? -1 : 1))) {
    s.x = 0
    s.y = y
    y += s.height + 160
  }
}
// A pack puts its own sections below everything else on the page, and moves nothing else
function arrangePack(): void {
  for (const p of [docs, lib, app]) {
    const others = kids(p).filter(n => !isOwn(n))
    stack(sectionsOf(p).filter(isOwn), others.length ? Math.max(...others.map(n => n.y + n.height)) + 160 : 0)
    for (const s of others) if (kids(s).some(isOwn)) for (const o of others)
      if (o.id !== s.id && s.x < o.x + o.width && o.x < s.x + s.width && s.y < o.y + o.height && o.y < s.y + s.height) note('“' + s.name + '” has new parts and lies over “' + o.name + '”. Move one of them by hand.')
  }
}
async function arrange(): Promise<void> {
  if (packId) arrangePack()
  else for (const p of [app, docs]) stack(sectionsOf(p), 0)
  await api.setCurrentPageAsync(app)
  if (screens.Home) api.viewport.scrollAndZoomIntoView([screens.Home])
}
function shownText(n: Layer, found: string[] = []): string[] {
  if (!n.visible) return found
  if (n.type === 'TEXT') found.push(n.characters)
  for (const k of kids(n)) shownText(k, found)
  return found
}
async function check(d: Design | Pack): Promise<void> {
  for (const s of sectionsOf(app)) for (const f of kids(s)) {
    report.screens++
    const want = d.expect[f.name]
    if (want) {
      const got = shownText(f)
      const missing = want.filter(x => !got.includes(x))
      const extra = got.filter(x => !want.includes(x))
      if (missing.length || extra.length) report.textDiffers[f.name] = { missing: missing.slice(0, 6), extra: extra.slice(0, 6) }
    }
    for (const g of f.findAllWithCriteria({ types: ['VECTOR'] })) {
      const q = Array.isArray(g.fills) ? g.fills[0] : undefined
      if (q && q.type === 'SOLID' && q.color.r + q.color.g + q.color.b === 0) report.blackIcons++
    }
    const content = f.findOne(n => n.name === 'Content')
    if (content && kids(content).some(k => k.width > f.width + 1)) report.tooWide.push(f.name)
  }
}
async function saveVersion(): Promise<void> {
  // Figma's own version history still covers the file if this does not work
  try {
    const saved = await within(Promise.resolve(api.saveVersionHistoryAsync('Before the Read Money plugin')), 20, 'Figma did not answer within 20 seconds')
    if (!saved) note('Figma did not confirm the saved version')
  } catch (e) { note('No version was saved first: ' + why(e)) }
}
type Step = [name: string, work: () => Promise<void>]
async function run(): Promise<void> {
  if (busy || !chosen) return
  const d = chosen
  busy = true
  report = emptyReport()
  packId = d.format === 'read-money-pack' ? d.pack : ''
  // The first three steps stop the run when they fail
  const steps: Step[] = [
    ['Save a version to go back to', saveVersion],
    ['Check the file and load fonts', () => openFile(d)],
    ['Remove what an earlier run made', () => (d.format === 'read-money-pack' ? clearPack(d) : clearOwn())],
    ...(d.format === 'read-money-pack' ? d.edits.map((e): Step => ['Edit: ' + e.replace(/-/g, ' '), EDITS[e]]) : []),
    ['Components', () => (d.format === 'read-money-pack' ? buildPackParts(d) : buildParts(d))],
    ...(d.format === 'read-money-pack' && d.patches?.length ? [['Change existing parts', () => patchAll(d.patches ?? [])] as Step] : []),
    ...d.sections.map((s): Step => [s.extra && !packId ? s.name + ', missing results' : s.name, () => buildSection(s)]),
    ...(packId ? [] : [['Repair existing screens', repair] as Step]),
    ['Prototype links', () => (d.format === 'read-money-pack' ? linkPack(d) : link(d))],
    ['Arrange the pages', arrange],
    ['Check the result', () => check(d)]
  ]
  say('steps', { names: steps.map(s => s[0]) })
  for (let i = 0; i < steps.length; i++) {
    const [name, step] = steps[i]
    say('step', { i, state: 'run' })
    pending = []
    try {
      await step()
      await settle()
      report.steps.push({ name, ok: true })
      say('step', { i, state: 'ok' })
    } catch (e) {
      report.steps.push({ name, ok: false, error: why(e), where: e instanceof Error ? String(e.stack).slice(0, 400) : '' })
      say('step', { i, state: 'fail', text: why(e) })
      if (i < 3) break
    }
  }
  busy = false
  say('done', { failed: report.steps.filter(s => !s.ok).length, report })
}
async function save(): Promise<void> {
  const list: [string, Layer][] = []
  if (app) for (const p of [app, docs]) for (const s of sectionsOf(p)) for (const f of kids(s)) list.push([s.name, f])
  say('files', { total: list.length + 1 })
  say('file', { name: 'report.json', text: JSON.stringify(report, null, 1) })
  for (const [folder, f] of list) {
    const name = (folder + '/' + f.name).replace(/[<>:"|?*\\]/g, '') + '.png'
    try {
      const bytes = await f.exportAsync({ format: 'PNG', constraint: { type: 'SCALE', value: 1 } })
      say('file', { name, bytes })
    } catch (e) { say('file', { name: name + '.txt', text: 'Could not export: ' + why(e) }) }
  }
  say('filesdone')
}

api.showUI(__html__, { width: 340, height: 520 })
try { api.root.setRelaunchData({ [ID]: '' }) } catch (e) { note('No shortcut was added: ' + why(e)) }
// The design or a pack, or null for any other file
function recognise(file: unknown): Design | Pack | null {
  if (typeof file !== 'object' || file === null) return null
  const f = file as Partial<Record<string, unknown>>
  if (f.format === 'read-money-design' && Array.isArray(f.sections)) return file as Design
  const lists = ['needs', 'edits', 'components', 'sections', 'links', 'variantLinks', 'flows']
  const isPack = f.format === 'read-money-pack' && f.version === 1 && typeof f.pack === 'string' && f.pack !== ''
  return isPack && typeof f.expect === 'object' && f.expect !== null && lists.every(k => Array.isArray(f[k])) ? file as Pack : null
}
api.ui.onmessage = async (m: { type: string; design?: unknown }): Promise<void> => {
  if (m.type === 'design') {
    chosen = recognise(m.design)
    const pack = chosen?.format === 'read-money-pack' ? chosen.pack : ''
    say('loaded', { ok: chosen !== null, kind: !chosen ? '' : pack ? 'pack' : 'design', pack })
  }
  // Anything unexpected is shown, never swallowed
  try {
    if (m.type === 'start') await run()
    if (m.type === 'save') await save()
  } catch (e) {
    busy = false
    report.steps.push({ name: m.type, ok: false, error: why(e), where: e instanceof Error ? String(e.stack).slice(0, 400) : '' })
    say('done', { failed: report.steps.filter(s => !s.ok).length, report })
  }
}
