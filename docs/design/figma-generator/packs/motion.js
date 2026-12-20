// Stage 1: navigation motion, sheets, loading and reduced motion for the phone.
// Screens here are copies of finished ones, so their text and amounts are the same.
definePack('motion', async () => {
  const W = 384, H = 832, TABS = ['Home', 'Transactions', 'Reports', 'Accounts'];
  const base = (await (await fetch('/read-money-design.json')).json()).links;
  const isSheet = n => SC[n].children.some(k => k.name === 'Scrim');
  const tabOf = n => { const b = SC[n].children.find(k => k.name === 'Navigation bar'); return b ? b._main.name.replace('Selected=', '') : null; };
  const phone = Object.keys(SC).filter(n => !/, (dark|full length)$|wide$|200%$/.test(n));
  const at = (n, root) => { const a = n.absoluteBoundingBox, b = root.absoluteBoundingBox; return { x: a.x - b.x, y: a.y - b.y, w: a.width, h: a.height }; };
  const round = v => Math.round(v * 10) / 10;
  const scrollOf = f => f.children.find(k => k.name.startsWith('Scroll area'));
  const copy = (from, name) => { const f = SC[from].clone(); f.name = name; return f; };
  const states = [], loading = [], still = [];

  packReplaces('spike');
  packEdit('remove-empty-tap-areas');

  // ---- One marker that slides, instead of a background inside each item.
  // inner names the marked layer inside an item. Without it, the item itself is marked
  const slide = (set, name, fill, corner, inner, inItems) => {
    for (const v of C[set].children) {
      const holder = inItems ? v.children[0] : v, up = inItems ? '0' : '';
      const on = holder.children.findIndex(i => /^(Selected=Yes|State=Selected)$/.test(i._main.name)), item = holder.children[on];
      const mark = inner ? item.children.find(k => k.name === inner) : item, m = at(mark, holder);
      packPatch(set, v.name, [up, on, inner ? item.children.indexOf(mark) : ''].filter(x => x !== '').join('.'), { set: [['f', null]] });
      packPatch(set, v.name, up, { at: 0, add: { t: 'F', n: name, f: fill, l: 'H', sh: 'FIXED', sv: 'FIXED', w: round(m.w), h: round(m.h), abs: 1, xy: [round(m.x), round(m.y)], cn: ['SCALE', 'MIN'], ...(corner ? { r: corner } : {}) } });
    }
  };
  slide('Navigation bar', 'Selected pill', 'L:bg/selected', 'full', 'Pill', true);
  for (const s of ['Period switch', 'Direction switch', 'Type switch']) slide(s, 'Selected background', 'L:bg/ink', 'full');
  slide('Source tabs', 'Selected line', 'L:bg/ink', null, 'Indicator');

  // ---- Each tab names its own content, so changing tab fades it in place and only the pill moves
  for (const n of phone) {
    const tab = tabOf(n); if (!tab) continue;
    SC[n].children.forEach((k, i) => {
      const name = k.name === 'Top bar, tab' ? 'Top bar, ' + tab : ['Scroll area', 'Period area', 'Filters area'].includes(k.name) ? k.name + ', ' + tab : null;
      if (name) packPatch(n, null, String(i), { set: [['n', name]] });
    });
  }

  // ---- Links between tabs
  for (const [from, path, , to, how] of base) if (how === 'tab' && from !== to && tabOf(from) && tabOf(to)) link2({ from, path, on: 'click', to, move: 'tab' });
  const tabLinks = name => { for (const t of TABS) link2({ from: name, path: ['Navigation bar', t], on: 'click', to: t, move: 'tab' }); };

  // ---- Sheets rise and drop, the dialog fades in
  const OVER = ['Scrim', 'Sheet', 'Dialog'];
  const lay = (under, over, name) => {           // the screen below, with the sheet of another one out of sight
    const f = copy(under, name);
    for (const k of f.children.filter(c => OVER.includes(c.name))) k.remove();
    for (const k of SC[over].children.filter(c => OVER.includes(c.name))) { const c = k.clone(); f.appendChild(c); c.layoutPositioning = 'ABSOLUTE'; c.x = k.x; c.y = k.name === 'Sheet' ? H : k.y; if (k.name !== 'Sheet') c.opacity = 0; }
    states.push(f);
  };
  const opens = [...new Set(base.filter(l => phone.includes(l[0]) && phone.includes(l[3]) && isSheet(l[3]) && !isSheet(l[0])).map(l => l[3]))];
  for (const n of opens) { lay(n, n, n + ', opening'); link2({ from: n + ', opening', on: 'delay', delay: 1, to: n, move: 'sheet' }); }
  for (const [from, path, , to] of base) if (opens.includes(to) && !isSheet(from)) link2({ from, path, on: 'click', to: to + ', opening', move: 'instant', swap: true });
  const made = new Set();
  for (const [from, path, , to, how] of base) {
    if (how === 'back' || !phone.includes(from) || !phone.includes(to) || !isSheet(from) || isSheet(to)) continue;
    // Deleting everything leads to another screen, so there is nothing to uncover
    if (SC[from].children.some(k => k.name === 'Dialog') && tabOf(to)) continue;
    const name = from + ', closing to ' + to;
    if (!made.has(name)) { made.add(name); lay(to, from, name); link2({ from: name, on: 'delay', delay: 1, to, move: 'instant' }); }
    link2({ from, path, on: 'click', to: name, move: 'leave', swap: true });
  }

  // ---- Loading icon: a passbook page whose lines fill one after another
  const icon = (name, size, step) => {
    const g = size === 48 ? { x: 8, y: 4, w: 32, h: 40, r: 4, s: 2, lx: 14, lw: 20, lh: 3, ly: [14, 22, 30] } : { x: 3, y: 1, w: 14, h: 18, r: 2, s: 1.5, lx: 6, lw: 8, lh: 2, ly: [5, 9, 13] };
    const c = figma.createComponent(); c.name = name; c.resize(size, size); c.fills = []; c.clipsContent = false;
    const page = rect(g.w, g.h, 'bg/surface', g.r); page.name = 'Page'; page.strokes = P('border/focus'); page.strokeWeight = g.s; page.strokeAlign = 'INSIDE'; c.appendChild(page); page.x = g.x; page.y = g.y;
    g.ly.forEach((y, i) => {
      const line = figma.createFrame(); line.name = 'Line ' + (i + 1); line.resize(g.lw, g.lh); line.fills = P('border/rule'); line.clipsContent = true; c.appendChild(line); line.x = g.lx; line.y = y;
      const ink = rect(g.lw, g.lh, i === 2 ? 'bg/attention' : 'bg/ink'); ink.name = 'Ink'; line.appendChild(ink); ink.x = step > i ? 0 : -g.lw; ink.y = 0;
    });
    return c;
  };
  const lib = figma.createSection(); lib.name = 'Loading components'; pgLib.appendChild(lib);
  for (const [size, x] of [[48, 40], [20, 440]]) {
    const name = 'Loading icon, ' + size;
    asSet([0, 1, 2, 3].map(s => icon('Step=' + s, size, s)), name, 'Passbook lines fill one after another: 1.2 seconds, then a short pause. Show it only after 300 ms. With reduced motion use the still icon.', 4, x, 64, lib);
    for (const s of [0, 1, 2]) variantLink({ component: name, from: 'Step=' + s, to: 'Step=' + (s + 1), on: 'delay', delay: 1, move: 'draw' });
    variantLink({ component: name, from: 'Step=3', to: 'Step=0', on: 'delay', delay: 250, move: 'fade' });
  }
  asSet([48, 20].map(s => icon('Size=' + s, s, 3)), 'Loading icon, still', 'For reduced motion. Always shown with words.', 2, 700, 64, lib);
  const progress = step => { const c = figma.createComponent(); c.name = 'Step=' + step; c.resize(W, 2); c.fills = P('border/rule'); c.clipsContent = true; const b = rect(128, 2, 'bg/ink'); b.name = 'Progress'; c.appendChild(b); b.x = step ? W : -128; b.y = 0; return c; };
  asSet([progress(0), progress(1)], 'Refresh line', 'Content is already there and is being checked again. Sits right under the top and moves nothing.', 1, 40, 200, lib);
  variantLink({ component: 'Refresh line', from: 'Step=0', to: 'Step=1', on: 'delay', delay: 1, move: 'pulse' });
  variantLink({ component: 'Refresh line', from: 'Step=1', to: 'Step=0', on: 'delay', delay: 1, move: 'instant' });
  const pulled = (state, step, text) => F('State=' + state, 'H', { comp: 1, w: W, h: 56, al: 'CENTER', ju: 'CENTER', gap: 12 }, [inst('Loading icon, 20', 'Step=' + step, {}, 'Loading icon'), T(text, 'Body/Large', 'text/secondary')]);
  asSet([pulled('Pulling', 2, 'Pull to check for missed alerts'), pulled('Running', 0, 'Checking for missed alerts')], 'Pull to refresh', 'The app has no internet access, so this looks for payment alerts that were missed. It ends with a message in words.', 1, 40, 280, lib);
  // The same size as the button it stands in for
  asSet([['Saving', 'Saving…'], ['Restoring', 'Restoring…']].map(([s, label]) => F('Action=' + s, 'H', { comp: 1, bg: 'bg/selected', r: 'surface', w: 352, h: 48, al: 'CENTER', ju: 'CENTER', gap: 8 }, [inst('Loading icon, 20', 'Step=0', {}, 'Loading icon'), T(label, 'Label/Large', 'text/ink')])), 'Button, loading', 'Keeps the size of the button. The label says what is happening, so the icon is never the only sign.', 1, 480, 280, lib);

  // ---- Skeletons, taken from the finished screens so nothing can jump
  const bones = figma.createSection(); bones.name = 'Skeletons'; pgLib.appendChild(bones);
  const skeleton = (n, x) => skeletonSet('Skeleton, ' + n.split(',')[0], skeletonBlocks(scrollOf(SC[n])), x, 64, bones);
  const bone = {}; ['Home', 'Transactions', 'Reports', 'Accounts', 'Payment, Priya S.'].forEach((n, i) => { bone[n] = skeleton(n, 40 + i * 1320); });
  // The three loading screens that exist get the new skeleton, and keep their old one hidden
  for (const n of ['Home', 'Reports', 'Accounts']) {
    const f = SC[n + ', loading'], i = String(f.children.indexOf(scrollOf(f)));
    packPatch(n + ', loading', null, i + '.0', { set: [['v', false]] });
    packPatch(n + ', loading', null, i, { add: { t: 'I', n: 'Skeleton', c: bone[n], v: 'Tone=A' } });
  }
  const bare = (from, name, version = 'Tone=A') => { const f = copy(from, name), a = scrollOf(f); a.children[0].remove(); a.appendChild(inst(bone[from], version, {}, 'Skeleton')); return f; };
  loading.push(bare('Transactions', 'Transactions, loading'), bare('Payment, Priya S.', 'Payment, loading'));
  tabLinks('Transactions, loading');
  link2({ from: 'Transactions, loading', on: 'delay', delay: 800, to: 'Transactions', move: 'fade' });
  link2({ from: 'Payment, loading', path: 'Back', on: 'click', to: 'BACK', move: 'screen' });
  link2({ from: 'Payment, loading', on: 'delay', delay: 800, to: 'Payment, Priya S.', move: 'fade' });

  // ---- Opening the app, refreshing and saving
  const opening = (name, part, version) => { const f = F(name, 'V', { bg: 'bg/page', w: W, h: H, al: 'CENTER', ju: 'CENTER', gap: 24 }, [inst(part, version, {}, 'Loading icon'), T('Opening your payments', 'Body/Large', 'text/secondary')]); f.clipsContent = true; return f; };
  loading.unshift(opening('Opening', 'Loading icon, 48', 'Step=0'));
  link2({ from: 'Opening', on: 'delay', delay: 1600, to: 'Home, loading', move: 'fade' });
  const pulledHome = (name, state) => { const f = copy('Home', name); scrollOf(f).children[0].insertChild(0, inst('Pull to refresh', 'State=' + state, {}, 'Pull to refresh')); return f; };
  const told = copy('Home', 'Home, up to date'), fab = told.children.find(k => k.name === 'Add payment');
  over(told, inst('Snackbar', null, { Text: 'Up to date', 'Show action': false }, 'Snackbar'), 16, fab.y - 60);
  const checking = copy('Reports', 'Reports, refreshing');
  over(checking, inst('Refresh line', 'Step=0', {}, 'Refresh line'), 0, Math.round(at(scrollOf(checking), checking).y));
  const saving = copy('Edit payment', 'Edit payment, saving'), area = saving.children.find(k => k.name === 'Save area'), save = area.findOne(k => k.name === 'Save'), spot = area.children.indexOf(save);
  save.remove(); area.insertChild(spot, inst('Button, loading', 'Action=Saving', {}, 'Save'));
  loading.push(pulledHome('Home, pulling', 'Pulling'), pulledHome('Home, refreshing', 'Running'), told, checking, saving);
  for (const n of ['Home, pulling', 'Home, refreshing', 'Home, up to date', 'Reports, refreshing']) tabLinks(n);
  link2({ from: 'Home, pulling', on: 'delay', delay: 600, to: 'Home, refreshing', move: 'change' });
  link2({ from: 'Home, refreshing', on: 'delay', delay: 1600, to: 'Home, up to date', move: 'change' });
  link2({ from: 'Home, up to date', on: 'delay', delay: 2000, to: 'Home', move: 'fade' });
  link2({ from: 'Reports, refreshing', on: 'delay', delay: 2400, to: 'Reports', move: 'fade' });
  const saveLink = base.find(l => l[0] === 'Edit payment' && l[2] === 'Save');
  link2({ from: 'Edit payment', path: saveLink[1], on: 'click', to: 'Edit payment, saving', move: 'instant', swap: true });
  link2({ from: 'Edit payment, saving', on: 'delay', delay: 1000, to: saveLink[3], move: 'fade' });

  // ---- The same steps with reduced motion: only fades, and loading stands still
  still.push(opening('Reduced, opening', 'Loading icon, still', 'Size=48'), bare('Home', 'Reduced, Home loading', 'Tone=Still'), copy('Home', 'Reduced, Home'), copy('Transactions', 'Reduced, Transactions'), copy('Filter by bank', 'Reduced, bank filter'), copy('Reports', 'Reduced, Reports'), copy('Payment, Priya S.', 'Reduced, payment'));
  const fade = (from, path, to) => link2({ from, path, on: 'click', to, move: 'fade' });
  link2({ from: 'Reduced, opening', on: 'delay', delay: 1600, to: 'Reduced, Home loading', move: 'fade' });
  link2({ from: 'Reduced, Home loading', on: 'delay', delay: 800, to: 'Reduced, Home', move: 'fade' });
  for (const n of ['Home', 'Transactions', 'Reports']) for (const t of ['Home', 'Transactions', 'Reports']) if (n !== t) fade('Reduced, ' + n, ['Navigation bar', t], 'Reduced, ' + t);
  const row = f => f.findOne(k => k.type === 'INSTANCE' && k.name === 'Priya S. ₹280');
  fade('Reduced, Home', row, 'Reduced, payment');
  fade('Reduced, Transactions', row, 'Reduced, payment');
  fade('Reduced, Transactions', 'Bank filter', 'Reduced, bank filter');
  fade('Reduced, bank filter', 'Scrim', 'Reduced, Transactions');
  fade('Reduced, payment', 'Back', 'BACK');

  section(pgApp, '4.15 Opening and loading', loading, 8);
  section(pgApp, '4.16 Motion states', states, 8);
  section(pgApp, '5.3 Reduced motion', still, 7);
  packFlow('17 Open the app', 'Opening');
  packFlow('18 Pull to refresh', 'Home, pulling');
  packFlow('19 Reduced motion', 'Reduced, opening');

  // ---- The guide
  const t3 = rows => table([260, 440, 324], rows), t2 = rows => table([320, 704], rows);
  const guide = doc('Motion', [para2('How things move in Read Money, and how they load. Play the journeys 17 to 19 on page 4, 5 to see it.'),
    h2('Rules'), t2([['Rule', 'Why'],
      ['Motion explains a change', 'Nothing moves only for decoration.'],
      ['Amounts appear at their true value', 'They fade in and never count up, so no figure on the screen is ever false.'],
      ['No bouncing', 'Money should feel steady.'],
      ['Only loading moves longer than 400 ms', 'Motion must not make a task slower.'],
      ['A tap always works', 'Motion and loading never block the navigation bar or Back.']]),
    h2('Times'), t3([['Name', 'Used for', 'Time and easing'],
      ['Feedback', 'Presses, chips, switches, amounts fading in', '150 ms, ease out'],
      ['Move', 'Tabs, sheets, filters, chart changes', '250 ms, ease out'],
      ['Leave', 'Closing a sheet', '200 ms, ease in'],
      ['Screen', 'Opening an inner screen, and back', '300 ms, ease out'],
      ['Draw', 'A chart the first time it is seen', '400 ms, ease out']]),
    h2('Navigation'), t3([['Change', 'Motion', 'Reduced motion'],
      ['Between tabs', 'The pill slides. The content fades in place', 'Both fade'],
      ['Inner screen and back', 'Slides in from the right. Back is the exact reverse', 'Fades'],
      ['Bottom sheet', 'Rises while the background dims, and drops again', 'Fades in place'],
      ['Dialog', 'Fades in while the background dims', 'The same'],
      ['Period and direction switch', 'The selected background slides', 'Changes at once'],
      ['Category opens or closes', 'The row grows and the arrow turns', 'Changes at once']]),
    h2('Loading'), t3([['State', 'When', 'Look'],
      ['Opening the app', 'The database takes longer than 300 ms', 'Loading icon and words'],
      ['First load of a screen', 'No content after 300 ms', 'Skeleton with the size and place of the content'],
      ['Refresh', 'Content is already there', 'A thin line under the top. Nothing else changes'],
      ['Pull to refresh', 'Pulled down on Home or Transactions', 'Checks for missed alerts, then says so in words'],
      ['Button', 'An action has started', 'Same size, a small icon and a label such as Saving…']]),
    para2('Once shown, a loading state stays for at least 400 ms, so it never flashes. With reduced motion the icon and the skeletons stand still.', 'Body/Large', 'text/secondary'),
    h2('Building it in Compose'), t2([['Motion', 'Compose'],
      ['Screens and back', 'Navigation 3 NavDisplay transitions and predictive back.'],
      ['Pill, switches and bars', 'animateDpAsState or updateTransition with tween.'],
      ['Sheets and dialogs', 'ModalBottomSheet, and Dialog with AnimatedVisibility.'],
      ['Category rows', 'AnimatedVisibility with expandVertically.'],
      ['Loading icon and skeletons', 'rememberInfiniteTransition.'],
      ['Pull to refresh', 'PullToRefreshBox with its own indicator.'],
      ['Reduced motion', 'Follow the system setting that removes animations, and use the fades above.']])]);
  section(pgDocs, '7 Motion', [guide], 1);
});
