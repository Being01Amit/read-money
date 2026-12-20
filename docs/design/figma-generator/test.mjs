// Runs the tests in tests/*.js inside headless Chrome, against the stand-in for Figma.
// Use: node docs/design/figma-generator/test.mjs [file]
// With --save and the name of a pack in packs/, it draws that pack and saves it as docs/design/read-money-<name>.json.
import fs from 'fs'; import os from 'os'; import path from 'path'; import http from 'http';
import { spawn, spawnSync } from 'child_process';
import vm from 'vm';
import { stripTypeScriptTypes } from 'node:module';

const here = path.dirname(decodeURIComponent(new URL(import.meta.url).pathname).replace(/^\/(\w:)/, '$1'));
const design = path.join(here, '..');
const fail = msg => { console.error('ERROR: ' + msg); process.exit(1); };

// Which test files to run.
const testsDir = path.join(here, 'tests');
const arg = process.argv[2];
const saveId = arg === '--save' ? process.argv[3] : '';
if (arg === '--save' && !/^[\w-]+$/.test(saveId || '')) fail('name the pack to save, for example: --save motion');
if (saveId === 'design') fail('a pack cannot be called design, because read-money-design.json is the original design.');
let files;
if (saveId) files = [];
else if (arg) {
  const f = [path.resolve(arg), path.join(testsDir, arg), path.join(testsDir, arg + '.js')].find(p => fs.existsSync(p) && fs.statSync(p).isFile());
  if (!f) fail('test file not found: ' + arg);
  files = [f];
} else {
  files = fs.readdirSync(testsDir).filter(f => f.endsWith('.js')).sort().map(f => path.join(testsDir, f));
}
if (!files.length && !saveId) fail('no test files found in ' + testsDir);

// Chrome, with a profile of its own. The user's Chrome is never touched.
const chrome = [process.env.CHROME, 'C:/Program Files/Google/Chrome/Application/chrome.exe', 'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe']
  .find(p => p && fs.existsSync(p));
if (!chrome) fail('Chrome not found. Install it, or set CHROME to the path of chrome.exe.');

// One way out: stop Chrome, remove the temp folder, exit. A folder that cannot be removed is a warning only.
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'readmoney-test-'));
let server, child, chromeRunning = false;
const stopChild = () => { if (chromeRunning) { chromeRunning = false; spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F']); } };
const cleanup = () => {
  try { server && server.close(); } catch {}
  try { fs.rmSync(tmp, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }); }
  catch (e) { console.error('WARNING: could not remove ' + tmp + ' (' + (e.code || e.message) + '). Delete it by hand.'); }
};
const finish = code => { stopChild(); cleanup(); process.exit(code); };
const die = msg => { console.error('ERROR: ' + msg); finish(1); };
process.on('SIGINT', () => die('stopped by the user.'));
process.on('SIGTERM', () => die('stopped.'));
process.on('uncaughtException', e => die(String(e && e.stack || e)));

// What the tests can use: test and equal, runFile for a design file or a pack, and two files to start from.
// freshFile, also called base, is the finished design. emptyFile has three empty pages. A test may change both.
// The design takes seconds to build, so it is built once and put back as it was each time a test asks for it.
// The drawing helpers in parts/ and the pack helpers in pack-tools.js can be used too.
// It sits in a block of its own, because page scripts share their names.
const harness = `{
window.TESTS = [];
window.LOAD_ERRORS = []; window.COUNTS = {};
window.test = (name, fn) => { COUNTS[window.CURRENT] = (COUNTS[window.CURRENT] || 0) + 1; TESTS.push({ name, fn }); };
window.equal = (actual, expected) => {
  const a = JSON.stringify(actual), e = JSON.stringify(expected);
  if (a !== e) { const x = new Error('values differ'); x.expected = e; x.actual = a; throw x; }
};
window.runFile = async json => { const r = await runPlayer(json); return r; };
const newFile = () => {
  document.getElementById('stage').replaceChildren();
  (0, eval)(document.getElementById('stand-in').textContent);
  MOCK.figma.saveVersionHistoryAsync = async () => ({ id: '1' });
};
window.emptyFile = async () => { newFile(); ['a', 'b', 'c'].forEach(MOCK.mkPage); await figma.setCurrentPageAsync(figma.root.children[0]); };
// Copies plain values all the way down. Layers and elements are kept as they are
const copyOf = v => Array.isArray(v) ? v.map(copyOf) : v && Object.getPrototypeOf(v) === Object.prototype ? Object.fromEntries(Object.entries(v).map(([k, x]) => [k, copyOf(x)])) : v;
const remember = () => {
  const mock = MOCK, page = figma.currentPage, stage = document.getElementById('stage'), shown = [...stage.childNodes];
  const layers = [...mock.byId].filter(([, n]) => n.el).map(([id, n]) => ({ id, n, values: copyOf({ ...n }), css: n.el.style.cssText, text: n._kids.length ? null : n.el.textContent }));
  const ids = new Set(mock.byId.keys());
  return () => {
    window.MOCK = mock; window.figma = mock.figma;
    Object.assign(mock, { strict: true, blockInstanceReactions: false, storeReactions: null, onui: null });
    for (const id of [...mock.byId.keys()]) if (!ids.has(id)) mock.byId.delete(id);
    for (const { n, values } of layers) { for (const k of Object.keys(n)) if (!(k in values)) delete n[k]; Object.assign(n, copyOf(values)); }
    for (const { n, css, text } of layers) { n.el.style.cssText = css; if (text === null) n.el.replaceChildren(...n._kids.map(k => k.el)); else if (n.el.textContent !== text) n.el.textContent = text; }
    stage.replaceChildren(...shown); mock.figma.currentPage = page;
  };
};
let built;
window.freshFile = async () => {
  if (!built) {
    newFile(); window.log = [];
    const errors = await replay();
    if (errors.length) throw Object.assign(new Error('past scripts failed'), { expected: '[]', actual: JSON.stringify(errors) });
    const report = await runFile('read-money-design.json');
    built = { report, putBack: remember() };
  }
  built.putBack();
  return copyOf(built.report);
};
window.base = freshFile;
}`;
const runner = `
(async () => {
  const out = { results: [] };
  try {
    if (SAVE) { await freshFile(); for (const n of PACK_AFTER[SAVE] || []) await runFile('read-money-' + n + '.json'); out.pack = await serializePack(SAVE); }
    for (const f of FILES) if (!COUNTS[f] && !LOAD_ERRORS.some(l => l.file === f)) LOAD_ERRORS.push({ file: f, message: 'registered no tests' });
    out.loadErrors = LOAD_ERRORS;
    for (const t of TESTS) {
      try { await t.fn(); out.results.push({ name: t.name, ok: true }); }
      catch (e) { out.results.push({ name: t.name, ok: false, message: String(e.message || e), expected: e.expected, actual: e.actual }); }
    }
  } catch (e) { out.fatal = String(e && e.stack || e); }
  const pre = document.createElement('pre'); pre.id = 'result';
  pre.textContent = btoa(unescape(encodeURIComponent(JSON.stringify(out))));
  document.body.appendChild(pre);
})();
`;

// The page: the stand-in preview, the harness, the tests, then the runner.
const previewPath = path.join(tmp, 'preview.html');
try {
const b = spawnSync(process.execPath, [path.join(here, 'build.mjs'), previewPath], { encoding: 'utf8' });
if (b.status !== 0) { console.error(b.stderr || b.stdout); die('build.mjs failed'); }
// A test file is checked here so a syntax error names the file. It is wrapped so a throw while loading is caught too.
const loadErrors = [];
const wrap = f => {
  const name = path.basename(f), src = fs.readFileSync(f, 'utf8');
  try { new vm.Script(src, { filename: name }); }
  catch (e) { loadErrors.push({ file: name, message: String(e.message) }); return 'window.CURRENT = ' + JSON.stringify(name) + ';'; }
  return 'window.CURRENT = ' + JSON.stringify(name) + '; try {\n' + src + '\n} catch (e) { LOAD_ERRORS.push({ file: ' + JSON.stringify(name) + ', message: String(e.message || e) }); }';
};
const script = s => '<script>' + s.replace(/<\/script/gi, '<\\/script') + '</script>\n';
const page = fs.readFileSync(previewPath, 'utf8') + '\n'
  + script(harness) + script('window.SAVE = ' + JSON.stringify(saveId) + '; window.FILES = ' + JSON.stringify(files.map(f => path.basename(f))) + ';')
  + files.map(f => script(wrap(f))).join('') + script('LOAD_ERRORS.push(...' + JSON.stringify(loadErrors) + ');') + script(runner);

// The plugin, with its types removed.
const origEmit = process.emitWarning;
process.emitWarning = (w, ...r) => { if (/stripTypeScriptTypes/.test(String(w && w.message || w))) return; return origEmit.call(process, w, ...r); };
const player = stripTypeScriptTypes(fs.readFileSync(path.join(design, 'figma-plugin/code.ts'), 'utf8'), { mode: 'strip' });

server = http.createServer((q, r) => {
  const u = q.url.split('?')[0];
  const send = (type, body) => { r.writeHead(200, { 'content-type': type + '; charset=utf-8', 'cache-control': 'no-store' }); r.end(body); };
  if (u === '/page.html') return send('text/html', page);
  if (u === '/player.js') return send('text/javascript', player);
  if (/^\/[\w.-]+\.json$/.test(u) && fs.existsSync(path.join(design, u))) return send('application/json', fs.readFileSync(path.join(design, u)));
  r.writeHead(404); r.end('not found');
}).listen(0, '127.0.0.1', () => {
  const url = 'http://127.0.0.1:' + server.address().port + '/page.html';
  let html = '', err = '', timedOut = false;
  child = spawn(chrome, ['--headless=new', '--disable-gpu', '--no-first-run', '--user-data-dir=' + path.join(tmp, 'profile'),
    '--virtual-time-budget=90000', '--dump-dom', url], { stdio: ['ignore', 'pipe', 'pipe'] });
  child.stdout.on('data', d => html += d); child.stderr.on('data', d => err += d);
  const timer = setTimeout(() => { timedOut = true; spawnSync('taskkill', ['/PID', String(child.pid), '/T', '/F']); }, 150000);
  chromeRunning = true;
  child.on('error', e => { clearTimeout(timer); chromeRunning = false; die('could not start Chrome: ' + e.message); });
  child.on('close', code => {
    clearTimeout(timer); chromeRunning = false;
    try {
    const m = /<pre id="result">([^<]*)<\/pre>/.exec(html);
    if (!m) {
      console.error('ERROR: ' + (timedOut ? 'Chrome took too long and was stopped.' : 'Chrome gave no test result (exit code ' + code + ').'));
      if (err.trim()) console.error(err.trim().split('\n').slice(-5).join('\n'));
      return finish(1);
    }
    const out = JSON.parse(Buffer.from(m[1], 'base64').toString('utf8'));
    const cut = s => s == null ? s : s.length > 2000 ? s.slice(0, 2000) + '... (cut)' : s;
    let bad = 0;
    for (const l of out.loadErrors || []) { bad++; console.log('FAIL  ' + l.file + ': ' + cut(l.message)); }
    for (const t of out.results) {
      if (t.ok) { console.log('ok    ' + t.name); continue; }
      bad++;
      console.log('FAIL  ' + t.name);
      if (t.expected !== undefined) { console.log('  expected: ' + cut(t.expected)); console.log('  actual:   ' + cut(t.actual)); }
      else console.log('  ' + cut(t.message));
    }
    if (out.pack && !bad) {
      const file = path.join(design, 'read-money-' + saveId + '.json');
      fs.writeFileSync(file, JSON.stringify(out.pack));
      console.log('saved ' + file);
      return finish(0);
    }
    if (out.fatal) { console.log('ERROR: ' + out.fatal); bad++; }
    const passed = out.results.length - out.results.filter(t => !t.ok).length;
    console.log(passed + ' passed' + (bad ? ', ' + bad + ' failed' : ''));
    if (!out.results.length) { console.error('ERROR: no tests ran.'); return finish(1); }
    finish(bad ? 1 : 0);
    } catch (e) { die(String(e && e.stack || e)); }
  });
});
} catch (e) { die(String(e && e.stack || e)); }
