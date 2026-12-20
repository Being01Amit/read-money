// Stage 3: tablets, landscape and resized windows.
// The sections come from the finished phone screens and are laid out again, so every text and amount is the same.
definePack('tablet', async () => {
  const TABS = ['Home', 'Transactions', 'Reports', 'Accounts'], ICON = { Home: 'home', Transactions: 'list', Reports: 'chart', Accounts: 'bank' }, RAIL = 80, STATUS = 36;
  const contentOf = n => SC[n].children.find(k => k.name.startsWith('Scroll area')).children[0];
  const at = (n, root) => { const a = n.absoluteBoundingBox, b = root.absoluteBoundingBox; return { x: a.x - b.x, y: a.y - b.y, w: a.width, h: a.height }; };
  const mainOf = k => k.type !== 'INSTANCE' ? '' : k._main.parent.type === 'COMPONENT_SET' ? k._main.parent.name : k._main.name;
  const lib = figma.createSection(); lib.name = 'Tablet components'; pgLib.appendChild(lib);

  // ---- The rail: one pill that slides, as in the bar on a phone
  const rail = (sel, h, add) => {
    const items = TABS.map(t => { const i = inst('Navigation item', 'Selected=' + (t === sel ? 'Yes' : 'No'), { Label: t, Icon: ICON[t] }, t); i.findOne(k => k.name === 'Pill').fills = []; i.findOne(k => k.name === 'Glyph').fills = P(t === sel ? 'text/ink' : 'text/secondary'); return [i, 'F']; });
    const plus = add ? [F('Add payment', 'H', { bg: 'bg/ink', r: 'surface', w: 56, h: 56, al: 'CENTER', ju: 'CENTER' }, [ic('add', 'text/on-ink')]), F('Space', 'V', { w: 56, h: 12 }, [])] : [];
    const f = F('Selected=' + sel, 'V', { comp: 1, bg: 'bg/surface', w: RAIL, h, p: [12, 0], al: 'CENTER' }, [...plus, ...items]);
    f.strokes = P('border/rule'); f.strokeAlign = 'INSIDE'; f.strokeTopWeight = 0; f.strokeBottomWeight = 0; f.strokeLeftWeight = 0; f.strokeRightWeight = 1;
    if (sel !== 'None') { const b = at(items[TABS.indexOf(sel)][0], f), pill = F('Selected pill', 'H', { bg: 'bg/selected', r: 'full', w: 56, h: 32 }, []); f.insertChild(0, pill); pill.layoutPositioning = 'ABSOLUTE'; pill.x = Math.round(b.x + (b.w - 56) / 2); pill.y = Math.round(b.y + 6); }
    return f;
  };
  asSet([...TABS, 'None'].map(t => rail(t, 764, true)), 'Navigation rail', 'For windows from 600 dp wide. The add button sits at the top. Compose: NavigationRail.', 5, 40, 64, lib);
  asSet([...TABS, 'None'].map(t => rail(t, 348, false)), 'Navigation rail, short', 'For windows under 480 dp high, such as a phone on its side. The add button moves to the corner.', 5, 640, 64, lib);

  // ---- Layout helpers
  // Bars get their length when the whole screen is laid out. Before that, a pane is still too wide
  let bars = [];
  const setBars = () => { const now = bars.map(([k]) => k.width); bars.forEach(([k, was, p], i) => { k.paddingRight = Math.round(p * now[i] / was * 100) / 100; }); bars = []; };
  // Puts a finished section into a column and lets it fill the width. Bars keep their share of the track
  const put = (column, n) => {
    const tracks = n.findAll ? n.findAll(k => /track$/i.test(k.name) && k.paddingRight != null).map(k => [k, k.width, k.paddingRight]) : []; for (const [k] of tracks) k.paddingRight = 0;
    column.appendChild(n); if (n.layoutPositioning !== 'ABSOLUTE') n.layoutSizingHorizontal = 'FILL';
    const go = k => { if (!k.children || k.type === 'INSTANCE') return; for (const c of k.children) { if (c.layoutPositioning !== 'ABSOLUTE' && c.type !== 'TEXT' && c.layoutSizingHorizontal === 'FIXED' && (k.layoutMode === 'VERTICAL' && c.width >= 350 || c.name === 'Rule' || k.name === 'Pair' || k.name === 'Received and net')) c.layoutSizingHorizontal = 'FILL'; go(c); } }; go(n);
    bars.push(...tracks.filter(([, was, p]) => was > 0 && p));
    return n;
  };
  const from = (screen, ...names) => { const used = new Set(), kids = contentOf(screen).children; return names.map(q => { const k = kids.find((c, i) => !used.has(i) && c.name === q && used.add(i)); if (!k) throw new Error(screen + ' has no section ' + q); return k.clone(); }); };
  const column = (name, nodes, o = {}) => { const c = F(name, 'V', { w: 100, gap: 0 }, []); for (const n of nodes.flat()) put(c, n); if (o.p) { c.paddingLeft = o.p; c.paddingRight = o.p; } return c; };
  // Two sections beside each other
  const pair = (a, b) => ({ pair: [a, b] });
  const pane = (parent, name, nodes, o = {}) => {
    const p = F(name, 'V', { bg: 'bg/page', w: o.w || 100, h: 100, al: o.max ? 'CENTER' : 'MIN' }, []); p.clipsContent = true; p.overflowDirection = 'VERTICAL'; parent.appendChild(p); p.layoutSizingVertical = 'FILL'; if (!o.w) p.layoutSizingHorizontal = 'FILL';
    if (o.edge) { p.strokes = P('border/rule'); p.strokeAlign = 'INSIDE'; p.strokeTopWeight = 0; p.strokeBottomWeight = 0; p.strokeRightWeight = 0; p.strokeLeftWeight = 1; }
    const c = F('Content', 'V', { w: o.max || 100, p: [0, 0, 24, 0] }, []); p.appendChild(c); if (!o.max) c.layoutSizingHorizontal = 'FILL';
    for (const n of nodes.flat()) {
      if (!n) continue;
      if (n.pair) { const row = F('Pair of sections', 'H', { w: 100, gap: 16 }, []); c.appendChild(row); row.layoutSizingHorizontal = 'FILL'; n.pair.forEach((list, i) => { const q = F('Side ' + (i + 1), 'V', { w: 100 }, []); row.appendChild(q); q.layoutSizingHorizontal = 'FILL'; for (const k of list) put(q, k); }); } else put(c, n);
    }
    return p;
  };
  const screens = {};
  const tablet = (name, w, h, o) => {
    const short = h < 480, f = F(name, 'V', { bg: 'bg/page', w, h }, []); f.clipsContent = true; const status = inst('Status bar'); f.appendChild(status); status.layoutSizingHorizontal = 'FILL';
    const body = F('Body', 'H', { w, h: h - STATUS }, []); f.appendChild(body); body.layoutSizingHorizontal = 'FILL'; body.layoutSizingVertical = 'FILL';
    if (w >= 600) { const r = inst(short ? 'Navigation rail, short' : 'Navigation rail', 'Selected=' + o.tab, {}, 'Navigation rail'); body.appendChild(r); r.layoutSizingVertical = 'FILL'; }
    const main = F('Main', 'V', { w: 100, h: 100 }, []); body.appendChild(main); main.layoutSizingHorizontal = 'FILL'; main.layoutSizingVertical = 'FILL';
    const top = o.top || tabTop(o.title); top.name = 'Top bar, ' + (o.title || o.tab); main.appendChild(top); top.layoutSizingHorizontal = 'FILL';
    if (o.area) { main.appendChild(o.area); o.area.name = 'Period area, ' + o.tab; o.area.layoutSizingHorizontal = 'FILL'; }
    const panes = F('Panes, ' + (o.title || o.tab), 'H', { w: 100, h: 100 }, []); main.appendChild(panes); panes.layoutSizingHorizontal = 'FILL'; panes.layoutSizingVertical = 'FILL';
    o.panes(panes); setBars();
    if (o.fab) { const b = inst('Add button', 'State=Default', {}, 'Add payment'); over(f, b, w - 24 - b.width, h - 24 - 56); }
    screens[name] = f; return f;
  };
  const periodArea = (period, source, extra) => { const line = contentOf(source).children.find(k => k.name === 'Period line').clone(), box = F('Period area', 'H', { p: [4, 16, 4, 16], gap: 24, al: 'CENTER', w: 800 }, [...(extra ? [extra] : []), inst('Period switch', 'Selected=' + period, {}, 'Period switch')]); box.appendChild(line); line.resize(352, 48); return box; };
  const PERIODS = { Month: '', Week: ', week', Day: ', day', Custom: ', custom' };

  // ---- Landscape, 1280 by 800
  const L = [1280, 800], T_ = 'Tablet, ';
  const homeLeft = n => from(n, 'Review banner', 'Month overview', 'Space', 'Today and this week', 'Where it went header', 'Where it went');
  const homeRight = () => from('Home', 'Recent payments header', 'Recent payments', 'Banks and apps header', 'Banks and apps');
  const home = (name, w, h, phone = 'Home') => tablet(name, w, h, { tab: 'Home', title: 'Read Money', panes: p => { pane(p, 'Left', homeLeft(phone)); pane(p, 'Right', homeRight(), { w: w >= 1200 ? 480 : 380, edge: true }); } });
  home(T_ + 'Home', ...L); home(T_ + 'Home, 12 December chosen', ...L, 'Home, 12 December chosen');

  const payment = (p, phone, o = {}) => {
    const top = F('Details bar', 'H', { w: 384, h: 56, p: [4, 4, 4, 16], al: 'CENTER' }, [[T('Payment', 'Title/Section'), 'F'], ...['edit', 'delete'].map(i => inst('Icon button', 'State=Default', { Icon: i }, i === 'edit' ? 'Edit' : 'Delete'))]);
    return pane(p, 'Details', [top, ...contentOf(phone).children.map(k => k.clone())], { edge: true, ...o });
  };
  const nothing = p => { const q = pane(p, 'Details', [], { edge: true }); q.primaryAxisAlignItems = 'CENTER'; const c = q.children[0]; c.counterAxisAlignItems = 'CENTER'; c.appendChild(inst('Empty state', null, { Icon: 'list', Title: 'Choose a payment', Body: 'Its details show here, beside the list.', 'Show button': false }, 'Nothing chosen')); };
  const marked = (p, row) => { const r = p.findAll(k => k.type === 'INSTANCE' && mainOf(k) === 'Transaction row' && k.name.startsWith(row))[0]; if (!r) throw new Error('No row ' + row); r.fills = P('bg/selected'); return r; };
  // Filters that stay open, from 1200 wide. One group shows its choices, the others show what is chosen
  const GROUPS = [['Category', 'category', 'Filter by category'], ['Bank or card', 'card', 'Filter by bank'], ['Payment app', 'phone', 'Filter by app'], ['Dates', 'calendar', 'Filter by dates']];
  const filters = (p, open, picked) => {
    const kids = [head('Filters')];
    for (const [g, icon, sheetName] of GROUPS) {
      const val = picked[g]; kids.push(li(g, val || 'All', icon, 'None', null, g + ' filter'));
      // The choices come from the sheet on the phone, with the chosen one ticked
      if (g === open && g !== 'Dates') { const picks = [sheetName + ', ' + val + ' chosen', sheetName + ', not known chosen', sheetName].find((n, j) => SC[n] && (j !== 1 || val === 'App not known')); kids.push(...SC[picks].findOne(k => k.name === 'Choices').children.map(k => k.clone())); }
    }
    return pane(p, 'Filters', kids, { w: 240 });
  };
  const listOf = (p, phone, o = {}) => {
    const s = SC[phone], dir = s.findOne(k => mainOf(k) === 'Direction switch'), sum = s.children.find(k => k.name === 'Result summary'), kids = [];
    if (o.search) { const b = s.children.find(k => k.name === 'Search bar').clone(); kids.push(b); }
    else if (dir) { const a = F('Switch area', 'V', { w: 384, p: [4, 16, 8, 16], gap: 8 }, [inst('Direction switch', dir._main.name, {}, 'Direction switch')]); if (o.chips) { const c = s.findOne(k => k.name === 'Filters'); a.appendChild(c.clone()); } kids.push(a); }
    if (sum) kids.push(sum.clone());
    return pane(p, 'List', [...kids, ...contentOf(phone).children.map(k => k.clone())], { edge: o.edge, w: o.w });
  };
  const trans = (name, phone, o) => tablet(T_ + name, ...L, { tab: 'Transactions', title: 'Transactions', panes: p => { filters(p, o.open || 'Bank or card', o.picked || {}); const l = listOf(p, phone, { w: 460, edge: true, search: o.search }); if (o.row) marked(l, o.row); if (o.pay) payment(p, o.pay); else nothing(p); } });
  trans('Transactions', 'Transactions', { row: 'Highway Fuels', pay: 'Payment, Highway Fuels' });
  trans('Transactions, Priya S.', 'Transactions', { row: 'Priya S.', pay: 'Payment, Priya S.' });
  trans('Transactions, HDFC Bank', 'Transactions, HDFC Bank', { picked: { 'Bank or card': 'HDFC Bank' }, row: 'Highway Fuels', pay: 'Payment, Highway Fuels' });
  trans('Transactions, Groceries', 'Transactions, Groceries', { open: 'Category', picked: { Category: 'Groceries' } });
  trans('Transactions, app not known', 'Transactions, app not known', { open: 'Payment app', picked: { 'Payment app': 'App not known' } });
  trans('Transactions, 1 to 10 December', 'Transactions, 1 to 10 December', { picked: { Dates: '1–10 December' } });
  trans('Transactions, money in', 'Transactions, money in', {});
  trans('Transactions, no results', 'Transactions, no results', { open: 'Dates', picked: { Category: 'Groceries', 'Payment app': 'Samsung Pay' } });
  trans('Transactions, search', 'Search, Green Leaf', { search: true });

  const has = (n, k) => contentOf(n).children.some(c => c.name === k);
  const report = (name, w, h, phone, period, o = {}) => tablet(name, w, h, { tab: 'Reports', title: 'Reports', area: periodArea(period, phone), panes: p => {
    const month = /^Reports(, 12 December chosen)?$/.test(phone);
    pane(p, 'Left', [...(has(phone, 'Unreviewed') ? from(phone, 'Unreviewed') : []), ...from(phone, 'Spending', 'Money in and out', 'Money in and out')]);
    pane(p, 'Right', [...(month ? [inst('Running total, wide', 'State=' + (/chosen/.test(phone) ? '12 December' : 'Drawn'), {}, 'Running total')] : []), ...contentOf(phone).children.slice(contentOf(phone).children.map(k => k.name).lastIndexOf('Money in and out') + 1).filter(k => !/^(Running total|Note)$/.test(k.name)).map(k => k.clone())], { edge: true });
  } });
  asSet([runningBand('Drawn', 15, true, 320)], 'Running total, narrow', 'The same chart for half a column on an upright tablet.', 1, 1340, 900, lib);
  asSet([['Drawn', 15], ['12 December', 12]].map(([s, d]) => runningBand(s, d, true, 568)), 'Running total, wide', 'The same chart for a pane of about 600 dp.', 2, 40, 900, lib);
  report(T_ + 'Reports', ...L, 'Reports', 'Month'); report(T_ + 'Reports, 12 December chosen', ...L, 'Reports, 12 December chosen', 'Month');
  report(T_ + 'Reports, week', ...L, 'Reports, week', 'Week'); report(T_ + 'Reports, day', ...L, 'Reports, day', 'Day'); report(T_ + 'Reports, custom dates', ...L, 'Reports, custom dates', 'Custom');

  const sources = (p, phone, title, o) => { const kids = contentOf(phone).children.filter(k => k.name !== 'Period line' && !/^(Space|More|Note)$/.test(k.name)); return pane(p, title, [head(title, null, title + ' title'), ...kids.map(k => k.clone())], o); };
  const accounts = (name, w, h, period, o = {}) => tablet(name, w, h, { tab: 'Accounts', title: 'Accounts', area: periodArea(period, 'Accounts' + PERIODS[period]), panes: p => {
    const l = sources(p, 'Accounts' + PERIODS[period], 'Banks and cards');
    if (o.source) { const r = l.findAll(k => k.type === 'INSTANCE' && mainOf(k) === 'Source row' && k.name === o.source)[0]; r.fills = P('bg/selected'); pane(p, 'Details', [head(o.source, 'Close', 'Source title'), ...contentOf('Source, ' + o.source).children.map(k => k.clone())], { edge: true }); }
    else sources(p, 'Accounts, apps' + PERIODS[period], 'Payment apps', { edge: true });
  } });
  accounts(T_ + 'Accounts', ...L, 'Month'); accounts(T_ + 'Accounts, week', ...L, 'Week'); accounts(T_ + 'Accounts, day', ...L, 'Day'); accounts(T_ + 'Accounts, custom dates', ...L, 'Custom'); accounts(T_ + 'Accounts, HDFC Bank', ...L, 'Month', { source: 'HDFC Bank' });

  const innerTop = title => inner(title);
  tablet(T_ + 'Review', ...L, { tab: 'Home', title: 'Payments to review', top: innerTop('Payments to review'), panes: p => {
    const rows = [['NTB', '2026-12-15'], ['Priya S.', '2026-12-15'], ['Nandini Tiffins', '2026-12-15']].map(([w]) => rowOf(w === 'Nandini Tiffins' ? PAY.find(q => q.who === w && q.status === 'Held') : pay(w, TODAY)));
    const l = pane(p, 'List', [head('3 to review'), band('To review', ruled(rows))], { w: 460 }); marked(l, 'Priya S.');
    const s = SC['Review 1, what was it for?']; pane(p, 'Question', [...contentOf('Review 1, what was it for?').children.map(k => k.clone()), s.children.find(k => k.name === 'Actions').clone()], { edge: true, max: 560 });
  } });
  tablet(T_ + 'Review, all caught up', ...L, { tab: 'Home', title: 'Payments to review', top: innerTop('Payments to review'), panes: p => { pane(p, 'Done', contentOf('Review, all caught up').children.map(k => k.clone()), { max: 560 }); } });

  const settings = (name, phone, row) => tablet(T_ + name, ...L, { tab: 'None', title: 'Settings', top: innerTop('Settings'), panes: p => { const l = pane(p, 'List', contentOf('Settings').children.map(k => k.clone()), { w: 460 }); l.findAll(k => k.type === 'INSTANCE' && k.name === row)[0].fills = P('bg/selected'); pane(p, 'Details', [head(row, null, 'Details title'), ...contentOf(phone).children.map(k => k.clone())], { edge: true, max: 600 }); } });
  settings('Backup and data', 'Backup and data', 'Backup and data'); settings('Alert sources', 'Alert sources', 'Alert sources');

  // What is a sheet or a full screen on a phone is a dialog here, at most 560 wide
  const cover = (under, name, box) => { const f = screens[T_ + under].clone(); f.name = T_ + name; over(f, F('Scrim', 'H', { bg: 'bg/scrim', w: L[0], h: L[1] }, []), 0, 0); f.appendChild(box); box.layoutPositioning = 'ABSOLUTE'; box.x = Math.round((L[0] - box.width) / 2); box.y = Math.round((L[1] - box.height) / 2); screens[f.name] = f; return f; };
  const boxOf = (name, nodes) => { const b = F(name, 'V', { bg: 'bg/surface', w: 560 }, []); b.topLeftRadius = b.topRightRadius = b.bottomLeftRadius = b.bottomRightRadius = 24; b.clipsContent = true; shadow(b, 'Shadow/Sheet'); for (const n of nodes) put(b, n); b.appendChild(F('Space', 'V', { w: 560, h: 12 }, [])); return b; };
  const addTop = SC['Add payment, filled'].children.find(k => k.name === 'Top bar, inner').clone();
  cover('Home', 'Add payment', boxOf('Dialog, add payment', [addTop, ...contentOf('Add payment, filled').children.map(k => k.clone()), SC['Add payment, filled'].children.find(k => k.name === 'Save area').clone()]));
  const sheetKids = SC['Change category, Food and drink chosen'].children.find(k => k.name === 'Sheet').children.filter(k => k.name !== 'Gesture bar').map(k => k.clone());
  const grip = sheetKids[0].findOne(k => /handle|grip/i.test(k.name)); if (grip) grip.visible = false;
  cover('Transactions, Priya S.', 'Change category', boxOf('Dialog, change category', sheetKids));
  const del = SC['Delete everything'].children.find(k => k.name === 'Dialog').clone(); cover('Backup and data', 'Delete everything', del);

  // ---- Loading: the size and place of the finished panes
  const bones = figma.createSection(); bones.name = 'Tablet skeletons'; pgLib.appendChild(bones);
  TABS.forEach((t, i) => {
    const f = screens[T_ + t], area = f.findOne(k => k.name.startsWith('Panes, ')), name = 'Skeleton, tablet ' + t; skeletonSet(name, skeletonBlocks(area), 40, 64 + i * 780, bones);
    const c = f.clone(); c.name = T_ + t + ', loading'; const p = c.findOne(k => k.name.startsWith('Panes, ')); for (const k of p.children.slice()) k.remove(); p.appendChild(inst(name, 'Tone=A', {}, 'Skeleton')); screens[c.name] = c;
  });

  // ---- Portrait, 800 by 1280: one main column, short sections in pairs
  const R = [800, 1280];
  tablet(T_ + 'Home, portrait', ...R, { tab: 'Home', title: 'Read Money', panes: p => pane(p, 'Column', [from('Home', 'Review banner', 'Month overview', 'Space', 'Today and this week'), pair(from('Home', 'Where it went header', 'Where it went'), from('Home', 'Banks and apps header', 'Banks and apps')), from('Home', 'Recent payments header', 'Recent payments')]) });
  tablet(T_ + 'Transactions, portrait', ...R, { tab: 'Transactions', title: 'Transactions', panes: p => listOf(p, 'Transactions', { chips: true }) });
  const pTop = SC['Payment, Highway Fuels'].children.find(k => k.name === 'Top bar, inner').clone();
  tablet(T_ + 'Payment, portrait', ...R, { tab: 'Transactions', title: 'Payment', top: pTop, panes: p => pane(p, 'Column', contentOf('Payment, Highway Fuels').children.map(k => k.clone())) });
  tablet(T_ + 'Reports, portrait', ...R, { tab: 'Reports', title: 'Reports', area: periodArea('Month', 'Reports'), panes: p => pane(p, 'Column', [from('Reports', 'Unreviewed', 'Spending'), pair(from('Reports', 'Money in and out', 'Money in and out'), [inst('Running total, narrow', 'State=Drawn', {}, 'Running total')]), from('Reports', 'Categories', 'Categories list')]) });
  tablet(T_ + 'Accounts, portrait', ...R, { tab: 'Accounts', title: 'Accounts', area: periodArea('Month', 'Accounts'), panes: p => pane(p, 'Column', [F('Tabs area', 'V', { w: 384, p: [0, 16, 8, 16] }, [inst('Source tabs', 'Selected=Banks and cards', {}, 'Source tabs')]), from('Accounts', 'Headline', 'How ₹30,380 was paid', 'How it was paid', 'Money out and in', 'Money out and in')]) });

  // ---- Other windows
  tablet('Split screen, Home', 640, 800, { tab: 'Home', title: 'Read Money', panes: p => pane(p, 'Column', [homeLeft('Home'), homeRight()]) });
  tablet('Split screen, Transactions', 640, 800, { tab: 'Transactions', title: 'Transactions', panes: p => listOf(p, 'Transactions', { chips: true }) });
  home('Window 960, Home', 960, 800);
  tablet('Window 960, Transactions', 960, 800, { tab: 'Transactions', title: 'Transactions', panes: p => { marked(listOf(p, 'Transactions', { w: 420, chips: true }), 'Highway Fuels'); payment(p, 'Payment, Highway Fuels'); } });
  const half = keep => { const m = from('Home', 'Month overview')[0], b = m.children[0]; for (const k of b.children.slice()) if (!keep.test(k.name)) k.remove(); return m; };
  tablet('Phone on its side, Home', 832, 384, { tab: 'Home', title: 'Read Money', fab: true, panes: p => { pane(p, 'Figures', [from('Home', 'Review banner'), half(/^(Spent|Received and net)$/)], { w: 360 }); pane(p, 'Chart', [half(/^(Month strip|Legend)$/)], { edge: true }); } });
  tablet('Phone on its side, Transactions', 832, 384, { tab: 'Transactions', title: 'Transactions', fab: true, panes: p => { const s = SC.Transactions, a = F('Switch area', 'V', { w: 384, p: [8, 16], gap: 8 }, [inst('Direction switch', 'Selected=All', {}, 'Direction switch'), s.findOne(k => k.name === 'Filters').clone()]); pane(p, 'Filters', [a], { w: 360 }); pane(p, 'List', contentOf('Transactions').children.map(k => k.clone()), { edge: true }); } });

  // ---- Dark
  const dark = TABS.map(t => { const f = recolour(screens[T_ + t].clone()); f.name = T_ + t + ', dark'; return f; });
  const portrait = Object.keys(screens).filter(n => /portrait$/.test(n)), other = Object.keys(screens).filter(n => !n.startsWith(T_)), land = Object.keys(screens).filter(n => n.startsWith(T_) && !/portrait$/.test(n));
  const start = F('Tablet start', 'V', { bg: 'bg/page', w: L[0], h: L[1], p: [48], gap: 24 }, [T('Read Money on a tablet', 'Title/Screen'), T('Choose a journey. All people, shops and amounts are made up.', 'Body/Large', 'text/secondary')]);
  const JOURNEYS = [['Move between the four tabs', 'home', 'Home, loading'], ['The list and a payment side by side', 'list', 'Transactions'], ['Filters that stay open', 'filter', 'Transactions, HDFC Bank'], ['Reports by day, week and month', 'chart', 'Reports'], ['Banks beside payment apps', 'bank', 'Accounts'], ['Review a payment', 'check', 'Review'], ['Add a payment', 'add', 'Add payment'], ['Settings and backup', 'settings', 'Backup and data'], ['Hold the tablet upright', 'phone', 'Home, portrait'], ['Dark theme', 'bank', 'Home, dark']];
  const menu = F('Journeys', 'V', { bg: 'bg/surface', w: 720 }, []); start.appendChild(menu); for (const n of ruled(JOURNEYS.map(([t, icon]) => li(t, null, icon, 'Arrow')))) put(menu, n);
  section(pgApp, '4.17 Tablet, landscape', land.map(n => screens[n]), 5); section(pgApp, '4.18 Tablet, portrait', portrait.map(n => screens[n]), 5);
  section(pgApp, '4.19 Other window sizes', other.map(n => screens[n]), 3); section(pgApp, '4.20 Tablet, dark', dark, 2); section(pgApp, '5.2 Tablet prototype', [start], 1);

  // ---- Links. A layer that a screen does not have is skipped, and the tests count what must be there
  const go = (f, path, to, move, o = {}) => { const q = SC[f], n = typeof path === 'function' ? path(q) : pick(q, path); if (!n || !SC[to] && to !== 'BACK' || f === to) return; const p = []; for (let c = n; c !== q; c = c.parent) p.unshift(c.parent.children.indexOf(c)); link2({ from: f, path: p.join('.'), on: 'click', to, move, ...o }); };
  const X = n => T_ + n, inPane = (p, test) => f => { const a = f.findOne(k => k.name === p); return a && a.findAll(test)[0]; }, row = (p, name) => inPane(p, k => k.type === 'INSTANCE' && k.name.startsWith(name));
  for (const [t, , to] of JOURNEYS) go('Tablet start', t, X(to), 'fade');
  const open = land.filter(n => !SC[n].children.some(k => k.name === 'Scrim'));
  const rails = (list, suffix, move = 'tab') => { for (const n of list) for (const t of TABS) go(n, ['Navigation rail', t], X(t) + suffix, move); };
  rails(open, ''); rails(portrait, ', portrait'); rails(dark.map(f => f.name), ', dark');
  for (const [a, b] of [['Split screen, Home', 'Split screen, Transactions'], ['Window 960, Home', 'Window 960, Transactions'], ['Phone on its side, Home', 'Phone on its side, Transactions']]) { go(a, ['Navigation rail', 'Transactions'], b, 'tab'); go(b, ['Navigation rail', 'Home'], a, 'tab'); }
  for (const n of open) {
    go(n, ['Navigation rail', 'Add payment'], X('Add payment'), 'change'); go(n, f => f.findOne(k => k.name === 'Settings' && mainOf(k) === 'Icon button'), X('Backup and data'), 'screen'); go(n, f => f.findOne(k => k.name === 'Search' && mainOf(k) === 'Icon button'), X('Transactions, search'), 'tab');
    if (/loading$/.test(n)) link2({ from: n, on: 'delay', delay: 1200, to: n.replace(', loading', ''), move: 'fade' });
  }
  for (const n of ['Home', 'Home, 12 December chosen']) { go(X(n), 'Review banner', X('Review'), 'screen'); go(X(n), row('Right', 'Priya S.'), X('Transactions, Priya S.'), 'tab'); go(X(n), 'Where it went header', X('Reports'), 'tab'); go(X(n), 'Banks and apps header', X('Accounts'), 'tab'); go(X(n), 'Recent payments header', X('Transactions'), 'tab'); go(X(n), k => k.findOne(q => mainOf(q) === 'Month strip'), X(n === 'Home' ? 'Home, 12 December chosen' : 'Home'), 'change'); }
  for (const n of open.filter(q => q.startsWith(X('Transactions')) && !/loading$/.test(q))) {
    const on = /HDFC/.test(n) ? 'HDFC Bank' : /Groceries/.test(n) ? 'Groceries' : /not known/.test(n) ? 'App not known' : null;
    for (const [label, to] of [['HDFC Bank', 'Transactions, HDFC Bank'], ['Groceries', 'Transactions, Groceries'], ['App not known', 'Transactions, app not known']]) go(n, inPane('Filters', k => mainOf(k) === 'Choice row' && k.name === label), X(on === label ? 'Transactions' : to), 'change');
    for (const [g, to] of [['Category', 'Transactions, Groceries'], ['Bank or card', 'Transactions, HDFC Bank'], ['Payment app', on === 'Groceries' ? 'Transactions, no results' : 'Transactions, app not known'], ['Dates', 'Transactions, 1 to 10 December']]) go(n, inPane('Filters', k => k.name === g + ' filter'), X(n === X(to) ? 'Transactions' : to), 'change');
    go(n, ['Direction switch', 'Money in'], X('Transactions, money in'), 'change'); go(n, ['Direction switch', 'All'], X('Transactions'), 'change');
    go(n, row('List', 'Priya S.'), X('Transactions, Priya S.'), 'change'); go(n, row('List', 'Highway Fuels'), X(/HDFC/.test(n) ? 'Transactions, HDFC Bank' : 'Transactions'), 'change');
    go(n, inPane('List', k => mainOf(k) === 'Button'), X('Transactions'), 'change'); go(n, inPane('List', k => k.name === 'Back'), X('Transactions'), 'tab');
  }
  go(X('Transactions, Priya S.'), row('Details', 'Category'), X('Change category'), 'change');
  const REP = { Month: 'Reports', Week: 'Reports, week', Day: 'Reports, day', Custom: 'Reports, custom dates' }, ACC = { Month: 'Accounts', Week: 'Accounts, week', Day: 'Accounts, day', Custom: 'Accounts, custom dates' };
  for (const map of [REP, ACC]) for (const n of open.filter(q => q.startsWith(X(map.Month)) && !/loading$/.test(q))) for (const k in map) go(n, ['Period switch', k], X(map[k]), 'change');
  go(X('Reports'), k => k.findOne(q => mainOf(q) === 'Month strip'), X('Reports, 12 December chosen'), 'change'); go(X('Reports, 12 December chosen'), k => k.findOne(q => mainOf(q) === 'Month strip'), X('Reports'), 'change'); go(X('Reports'), row('Right', 'Groceries'), X('Transactions, Groceries'), 'tab');
  for (const n of ['Accounts', 'Accounts, week', 'Accounts, day', 'Accounts, custom dates']) go(X(n), inPane('Banks and cards', k => mainOf(k) === 'Source row' && k.name === 'HDFC Bank'), X('Accounts, HDFC Bank'), 'change');
  go(X('Accounts, HDFC Bank'), inPane('Details', k => k.name === 'Source title'), X('Accounts'), 'change'); go(X('Accounts, HDFC Bank'), inPane('Details', k => k.name === 'See payments'), X('Transactions, HDFC Bank'), 'tab');
  go(X('Review'), 'Back', X('Home'), 'tab'); go(X('Review'), 'Confirm', X('Review, all caught up'), 'change'); go(X('Review, all caught up'), 'Back', X('Home'), 'tab'); go(X('Review, all caught up'), f => f.findOne(k => mainOf(k) === 'Button'), X('Home'), 'tab');
  for (const n of ['Backup and data', 'Alert sources']) { go(X(n), 'Back', X('Home'), 'tab'); go(X(n), row('List', 'Backup and data'), X('Backup and data'), 'change'); go(X(n), row('List', 'Alert sources'), X('Alert sources'), 'change'); }
  go(X('Backup and data'), row('Details', 'Delete everything'), X('Delete everything'), 'change');
  for (const [n, under, shut] of [['Add payment', 'Home', ['Back', 'Save']], ['Change category', 'Transactions, Priya S.', ['Save']], ['Delete everything', 'Backup and data', ['Cancel']]]) { go(X(n), f => f.children.find(k => k.name === 'Scrim'), X(under), 'change', { swap: true }); for (const b of shut) go(X(n), f => f.children[f.children.length - 1].findOne(k => k.name === b), X(under), 'change', { swap: true }); }
  go(X('Transactions, portrait'), row('List', 'Highway Fuels'), X('Payment, portrait'), 'screen'); go(X('Payment, portrait'), 'Back', X('Transactions, portrait'), 'screen');
  packFlow('T0 Tablet journeys', 'Tablet start'); packFlow('T1 Split screen', 'Split screen, Home'); packFlow('T2 A wider window', 'Window 960, Home'); packFlow('T3 A phone on its side', 'Phone on its side, Home');
  for (const [i, t] of ['Transactions', 'Reports', 'Accounts'].entries()) packFlow('T' + (i + 4) + ' ' + t + ' while loading', X(t + ', loading'));

  // ---- The guide
  const t2 = rows => table([320, 704], rows), t3 = rows => table([240, 392, 392], rows), t4 = rows => table([200, 220, 604], rows);
  const guide = doc('Responsive layout', [para2('How the app uses the space it gets. It follows the window, not the device, so split screen and resized windows work the same way.'),
    h2('Window sizes'), t4([['Width', 'Navigation', 'Content'], ['Under 600', 'Bar at the bottom', 'One column, as on a phone'], ['600 to 839', 'Rail at the side, 80 wide', 'One main column. Short sections sit in pairs'], ['840 to 1199', 'Rail', 'Two panes. Filters are chips above the list'], ['1200 and up', 'Rail', 'Two panes, and Transactions also keeps its filters open'], ['Under 480 high', 'Rail without the add button', 'Figures beside the chart. The add button sits in the corner']]),
    h2('Screens'), t3([['Screen', '600 to 839', '840 and up'], ['Home', 'One column, with spending and banks as a pair', 'Figures and chart on the left, recent payments and banks on the right'], ['Transactions', 'A list with chips. A payment opens as a full screen', 'The list beside the details. The chosen row stays marked'], ['Reports', 'Money in and out beside the running total', 'Spending on the left, running total and categories on the right'], ['Accounts', 'Tabs for banks and payment apps', 'Banks beside payment apps. Each adds up to all spending'], ['Review and settings', 'Full screen', 'The list beside the chosen item'], ['Add, edit and choices', 'Dialog, at most 560 wide', 'The same']]),
    h2('Parts'), t2([['Part', 'How it adapts'], ['Charts', 'Fill their pane, up to about 720 wide. The height stays 164 and labels keep their size.'], ['Lists', 'Fill their pane. Rows keep their height.'], ['Sheets', 'A sheet below 600, a dialog from 600.'], ['Space at the sides', '16 below 600, 24 from 600, 32 from 1200 in the app. The drawings use 16 inside each pane.'], ['Text', 'Never changes with the window. Only the font size of the user changes it.']]),
    h2('When the window changes'), t2([['Change', 'What happens'], ['Any size', 'The chosen payment, filters, period and place in the list are kept.'], ['From two panes to one', 'Shows the details if a payment was chosen, otherwise the list.'], ['Past 600 wide', 'An open sheet becomes a dialog, and the other way round.'], ['While the edge is dragged', 'The layout changes at once. Nothing is animated.']]),
    h2('Building it in Compose'), t2([['Part', 'Compose'], ['Window size', 'currentWindowAdaptiveInfo and its window size class.'], ['Navigation', 'NavigationSuiteScaffold, or NavigationBar and NavigationRail.'], ['List and details', 'A list-detail scene in Navigation 3, or ListDetailPaneScaffold.'], ['Pairs of sections', 'A Row with weights inside the column.'], ['Dialogs', 'Dialog with a width of at most 560 dp.']])]);
  section(pgDocs, '8 Responsive layout', [guide], 1);
}, ['motion', 'charts']);
