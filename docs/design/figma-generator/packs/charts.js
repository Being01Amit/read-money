// Stage 2: charts that draw themselves, the running total chart, and choosing a part of a share strip.
// The finished screens stay complete. A copy of each, called “…, drawing”, shows first. There a cover in the background
// colour lies on each bar and slides off it, because Figma draws a bar that changes size as two shapes. Then the finished
// screen takes its place. Figma remembers that a chart was drawn, so it plays once.
definePack('charts', async () => {
  const W = 384, TABS = ['Home', 'Transactions', 'Reports', 'Accounts'];
  const scrollOf = f => f.children.find(k => k.name.startsWith('Scroll area'));
  const at = (n, root) => { const a = n.absoluteBoundingBox, b = root.absoluteBoundingBox; return { x: a.x - b.x, y: a.y - b.y, w: a.width, h: a.height }; };
  const mainOf = k => k.type !== 'INSTANCE' ? '' : k._main.parent.type === 'COMPONENT_SET' ? k._main.parent.name : k._main.name;
  const round = v => Math.round(v * 10) / 10;
  const box = (name, w, h, fill, clip) => { const f = figma.createFrame(); f.name = name; f.resize(w, h); f.fills = fill ? P(fill) : []; f.clipsContent = !!clip; return f; };
  const put = (parent, n, x, y) => { parent.appendChild(n); n.x = x; n.y = y; return n; };

  // ---- Covers for every bar that is in view when a screen opens
  const covers = n => {
    const area = scrollOf(SC[n]), out = [], add = (k, way, colour, name) => { const b = at(k, area); if (b.y < area.height && b.h > 0.5 && b.w > 0.5) out.push({ ...b, way, colour, name }); };
    const walk = k => {
      if (k.visible === false) return;
      const main = mainOf(k);
      // Days without spending and the ticks for money in are marks, not bars
      if (/^(Chart bar|Broken chart bar)$/.test(main)) { if (!/^Money in/.test(k.name) && k._main.name !== 'Kind=No spending') add(k, 'up', 'bg/surface', k.name); return; }
      if (main === 'Share strip') return add(k, 'right', 'bg/surface', 'Share strip');
      if (/track$/i.test(k.name)) { if (k.children.some(c => c.name === 'Bar' && c.visible !== false)) add(k, 'right', 'chart/track', k.name); return; }
      for (const c of k.children || []) walk(c);
    };
    walk(area.children[0]); return { h: Math.ceil(area.height), out };
  };
  window.coversOf = covers;
  const lib = figma.createSection(); lib.name = 'Chart drawing'; pgLib.appendChild(lib);
  const drawn = ['Home', 'Home, alerts stopped', 'Reports', 'Reports, week', 'Reports, day', 'Reports, custom dates', 'Reports, November', 'Accounts', 'Accounts, week', 'Accounts, day', 'Accounts, custom', 'Accounts, apps', 'Accounts, apps, week', 'Accounts, apps, day', 'Accounts, apps, custom', 'Category, Groceries', 'Source, HDFC Bank', 'Source, Google Pay'];
  drawn.forEach((n, i) => {
    const { h, out } = covers(n), name = 'Draw, ' + n;
    const version = done => {
      const c = figma.createComponent(); c.name = 'Drawn=' + (done ? 'Yes' : 'No'); c.resize(W, h); c.fills = []; c.clipsContent = true;
      out.forEach((b, j) => {
        // Half a pixel more on each side of a column, so no edge of it shows through
        const m = b.way === 'up' ? 0.5 : 0, w = round(b.w + 2 * m), t = round(b.h + 2 * m), hole = put(c, box('Bar ' + (j + 1) + ', ' + b.name, w, t, null, true), round(b.x - m), round(b.y - m));
        const cover = rect(w, t, b.colour); cover.name = 'Cover'; put(hole, cover, done && b.way === 'right' ? w : 0, done && b.way === 'up' ? -t : 0);
      });
      return c;
    };
    asSet([version(false), version(true)], name, 'Lies over the bars of this screen and uncovers them once, in 400 ms. The amounts are never covered. With reduced motion it is left out.', 2, 40 + (i % 6) * 880, 64 + Math.floor(i / 6) * 820, lib);
    variantLink({ component: name, from: 'Drawn=No', to: 'Drawn=Yes', on: 'delay', delay: 1, move: 'draw' });
  });

  // ---- Running total: this month against last month, one step for each day
  const totals = figma.createSection(); totals.name = 'Running total'; pgLib.appendChild(totals);
  asSet([runningBand('Start', 15, false), runningBand('Drawn', 15, true), runningBand('12 December', 12, true)], 'Running total', 'Spending so far this month as a solid line, last month dashed. The line goes up in steps, because money is spent on days. Both start at ₹0 on one scale. For TalkBack: the sentence above it, then a table of days and amounts.', 3, 40, 64, totals);
  variantLink({ component: 'Running total', from: 'State=Start', to: 'State=Drawn', on: 'delay', delay: 1, move: 'draw' });
  for (const [n, state] of [['Reports', 'Drawn'], ['Reports, Groceries open', 'Drawn'], ['Reports, 12 December chosen', '12 December']]) {
    const f = SC[n], area = scrollOf(f), content = area.children[0], spot = content.children.map(k => k.name).lastIndexOf('Money in and out') + 1;
    packPatch(n, null, f.children.indexOf(area) + '.0', { at: spot, add: { t: 'I', n: 'Running total', c: 'Running total', v: 'State=' + state, sh: 'FILL' } });
  }

  // ---- The drawing screens, and the links that lead to them
  // A fresh navigation bar, because a copy is made from before the bar got its sliding pill
  const freshBar = f => {
    const old = f.children.find(k => k.name === 'Navigation bar'); if (!old) return;
    const spot = f.children.indexOf(old), sel = old._main.name; old.remove();
    const bar = inst('Navigation bar', sel, {}, 'Navigation bar'); f.insertChild(spot, bar);
    for (const t of TABS) bar.findOne(k => k.name === t).findOne(k => k.name === 'Glyph').fills = P('Selected=' + t === sel ? 'text/ink' : 'text/secondary');
  };
  const first = drawn.map(n => {
    const f = SC[n].clone(); f.name = n + ', drawing'; freshBar(f); const content = scrollOf(f).children[0];
    if (n === 'Reports') { const t = inst('Running total', 'State=Start', {}, 'Running total'); content.insertChild(content.children.map(k => k.name).lastIndexOf('Money in and out') + 1, t); t.layoutSizingHorizontal = 'FILL'; }
    over(content, inst('Draw, ' + n, 'Drawn=No', {}, 'Draw, ' + n), 0, 0);
    // Longer than the change of screen and the drawing together, also on a slow computer. Every tap works meanwhile
    link2({ from: f.name, on: 'delay', delay: 1000, to: n, move: 'instant' });
    if (f.children.some(k => k.name === 'Navigation bar')) { for (const t of TABS) link2({ from: f.name, path: ['Navigation bar', t], on: 'click', to: drawn.includes(t) && t !== n ? t + ', drawing' : t, move: 'tab' }); }
    return f;
  });
  section(pgApp, '4.16.1 Charts drawing', first, 9);
  const base = await (await fetch('/read-money-design.json')).json(), motion = await (await fetch('/read-money-motion.json')).json();
  const hasBar = n => SC[n].children.some(k => k.name === 'Navigation bar'), isSheet = n => SC[n].children.some(k => k.name === 'Scrim');
  // Going back from a chosen day or an opened row shows the same chart again, so it is not drawn
  const same = (from, to) => /(chosen|open|more detail)$/.test(from) && from.startsWith(to);
  for (const l of motion.links) if (drawn.includes(l.to) && !same(l.from, l.to) && (l.move === 'tab' || l.from === 'Reports, dates chosen, closing to Reports, custom dates')) link2({ ...l, raw: true, to: l.to + ', drawing' });
  for (const [from, path, , to, how, keep] of base.links) {
    if (how === 'back' || from === to || !drawn.includes(to) || isSheet(from) || same(from, to) || how === 'tab' && hasBar(from) && hasBar(to)) continue;
    link2({ from, path, on: 'click', to: to + ', drawing', move: { tab: 'fade', push: 'screen', change: 'change' }[how], keep: keep === 1 });
  }
  // What can be tapped on a finished screen can be tapped while it is being drawn
  const opened = n => SC[n + ', opening'] ? n + ', opening' : n;
  for (const [from, path, , to, how, keep] of base.links) {
    if (!drawn.includes(from) || how === 'tab' && TABS.includes(to) && path.split('.').length === 3 && SC[from].children[+path.split('.')[0]].name === 'Navigation bar') continue;
    if (from === to) continue;
    const spot = path.split('.').map(Number); if (from === 'Reports' && SC[from].children[spot[0]].name.startsWith('Scroll area') && spot[2] >= 5) spot[2]++;
    const draws = drawn.includes(to) && !same(from, to), sheet = how !== 'back' && opened(to) !== to;
    link2({ from: from + ', drawing', path: spot.join('.'), on: 'click', to: how === 'back' ? 'BACK' : draws ? to + ', drawing' : sheet ? opened(to) : to, move: how === 'back' ? 'screen' : sheet ? 'instant' : { tab: hasBar(to) ? 'tab' : 'fade', push: 'screen', change: 'change' }[how], keep: keep === 1, swap: sheet });
  }
  for (const [from, to] of base.loading) if (drawn.includes(to)) link2({ from, on: 'delay', delay: 800, to: to + ', drawing', move: 'fade' });

  // ---- Choosing a part of a share strip: the others fade and its row is marked
  const chosen = [];
  for (const [from, part, name] of [['Accounts', 'HDFC Bank', 'Accounts, HDFC Bank chosen'], ['Accounts, apps', 'Samsung Pay', 'Accounts, apps, Samsung Pay chosen']]) {
    const f = SC[from].clone(); f.name = name;
    freshBar(f);
    const content = scrollOf(f).children[0], strip = content.findOne(k => mainOf(k) === 'Share strip');
    for (const k of strip.children) if (k.name !== part) { const b = at(k, content), veil = rect(round(b.w), round(b.h), 'bg/surface'); veil.name = 'Faded, ' + k.name; veil.opacity = 0.6; over(content, veil, round(b.x), round(b.y)); }
    const row = content.findOne(k => k.type === 'INSTANCE' && mainOf(k) === 'Source row' && k.name === part), b = at(row, content), mark = figma.createRectangle();
    mark.resize(W - 8, round(b.h) - 2); mark.name = 'Chosen row'; mark.fills = []; mark.strokes = P('border/focus'); mark.strokeWeight = 2; mark.strokeAlign = 'INSIDE'; mark.cornerRadius = 8; over(content, mark, 4, round(b.y) + 1);
    chosen.push(f);
    link2({ from, path: ['Share strip', part], on: 'click', to: name, move: 'change' });
    link2({ from: name, path: ['Share strip', part], on: 'click', to: from, move: 'change' });
    for (const t of TABS) if (t !== 'Accounts') link2({ from: name, path: ['Navigation bar', t], on: 'click', to: drawn.includes(t) ? t + ', drawing' : t, move: 'tab' });
    link2({ from: name, path: ['Navigation bar', 'Accounts'], on: 'click', to: from, move: 'change' });
  }
  section(pgApp, '4.8.1 Accounts, a part chosen', chosen, 2);

  // ---- The guide
  const t2 = rows => table([320, 704], rows), t3 = rows => table([240, 392, 392], rows);
  const guide = doc('Charts in motion', [para2('How charts appear, change and answer a tap. The times are in the Motion guide.'),
    h2('Rules'), t2([['Rule', 'Why'],
      ['Amounts are there from the start', 'Only the bars move. No figure is ever counted up or covered.'],
      ['Bars start at the ruled line or at the left', 'Length is the meaning of a bar, so it grows from zero.'],
      ['A chart draws itself once', 'Coming back to a tab shows it finished. In the app, remember this until the app closes.'],
      ['All bars move together', 'One after another would suggest an order that is not there.'],
      ['Reduced motion', 'Charts are simply there. Nothing is drawn.']]),
    h2('Charts'), t3([['Chart', 'Appears', 'Answers a tap'],
      ['Month, week, seven and ten days', 'Columns grow from the ruled line, 400 ms', 'The chosen day stays ink, the others turn pale, and the line above shows its date and amount'],
      ['Spent, received and category bars', 'Grow from the left, 400 ms', 'A category opens its details'],
      ['Share strip', 'Uncovered from left to right, 400 ms', 'The other parts fade and the row of the chosen one is marked'],
      ['Bank and payment app rows', 'Both bars grow from the left, 400 ms', 'Opens the bank or app'],
      ['Running total', 'Uncovered from left to right, 400 ms', 'A line marks the day on both months, and the sentence above compares them']]),
    para2('When the period changes, the old chart fades out and the new one draws itself. A chart below the first screen is drawn when it scrolls into view. The prototype cannot show that, so charts further down are finished from the start.', 'Body/Large', 'text/secondary'),
    h2('Running total'), t2([['Detail', 'Rule'],
      ['What counts', 'Expenses minus refunds. Moves between own accounts and held payments are left out, as everywhere.'],
      ['Scale', 'One scale from ₹0 for both months.'],
      ['Telling the months apart', 'This month is a thick solid line that stops today. Last month is thin and dashed. Each has its name and amount beside it.'],
      ['When it is shown', 'Month view only, and only if the month before has payments.'],
      ['TalkBack and 200% text', 'The sentence above the chart, then a table of days and amounts.']]),
    h2('Building it in Compose'), t2([['Part', 'Compose'],
      ['Columns and bars', 'Canvas or Box with a height or width from animateFloatAsState, tween of 400 ms.'],
      ['Drawn once', 'Keep a drawn flag for each chart in the view model, not in the composable.'],
      ['Share strip', 'A Row with weights. Fade the other parts with animateFloatAsState.'],
      ['Running total', 'Canvas with two step paths, revealed with clipRect.']])]);
  section(pgDocs, '7.1 Charts in motion', [guide], 1);
  packFlow('20 Transactions while loading', 'Transactions, loading');
  packFlow('21 A payment while loading', 'Payment, loading');
  packFlow('22 Reports being checked again', 'Reports, refreshing');
}, ['motion']);
