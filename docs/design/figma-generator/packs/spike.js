// A small test in the real file: does a chart draw itself, does a sheet rise, does a tab pill slide?
// Everything here is a copy, so nothing in the finished design changes. The motion pack takes it out again.
definePack('spike', async () => {
  const lib = figma.createSection(); lib.name = 'Motion test components'; pgLib.appendChild(lib);

  // 1. The bars grow from the line. The amounts are there from the start
  const q = PERIOD.Month, days = eachDay(q.a, q.b), vals = days.map(d => sum(q.list.filter(p => p.date === d), spend)), ins = days.map(d => q.list.some(p => p.date === d && p.type === 'Income'));
  const chart = drawnYet => {
    const c = strip('Drawn=' + (drawnYet ? 'Yes' : 'No'), days, vals, ins, { slots: 31, label: 'Today, ' + longDay(TODAY), amount: inr(vals[vals.length - 1]), ticks: [1, 8, 15] });
    if (!drawnYet) for (const b of c.children) if (/^Day \d+$/.test(b.name)) { const line = b.y + b.height; b.resize(b.width, 2); b.y = line - 2; }
    return c;
  };
  asSet([chart(false), chart(true)], 'Test chart', 'Motion test only. Drawn=No turns into Drawn=Yes.', 2, 40, 64, lib);
  variantLink({ component: 'Test chart', from: 'Drawn=No', to: 'Drawn=Yes', on: 'delay', delay: 1, move: 'draw' });

  // 2. One pill of its own, so it can slide from tab to tab
  const tabs = [['Home', 'home'], ['Transactions', 'transactions'], ['Reports', 'reports'], ['Accounts', 'accounts']];
  const bar = sel => {
    const old = C['Navigation bar'].children.find(v => v.name === 'Selected=' + sel);
    const row = F('Items', 'H', { w: 384, h: 64 }, []);
    for (const [label] of tabs) {
      const item = inst('Navigation item', 'Selected=' + (label === sel ? 'Yes' : 'No'), { Label: label }, label);
      const from = old.findOne(n => n.name === label && n.type === 'INSTANCE').componentProperties, icon = Object.keys(from).find(k => k.startsWith('Icon'));
      item.setProperties({ [Object.keys(item.componentProperties).find(k => k.startsWith('Icon'))]: from[icon].value });
      const pill = item.findOne(n => n.name === 'Pill'); pill.fills = [];
      item.findOne(n => n.name === 'Glyph').fills = P(label === sel ? 'text/ink' : 'text/secondary');
      row.appendChild(item); item.layoutSizingHorizontal = 'FILL';
    }
    const handle = rect(112, 4, 'border/strong', 2); handle.name = 'Gesture handle';
    const f = F('Selected=' + sel, 'V', { comp: 1, bg: 'bg/surface', w: 384 }, [[row, 'F'], [F('Gesture area', 'H', { al: 'CENTER', ju: 'CENTER', w: 384, h: 24 }, [handle]), 'F']]);
    edges(f, 1, 0);
    const pill = F('Selected pill', 'H', { bg: 'bg/selected', r: 'full', w: 56, h: 32 }, []);
    row.insertChild(0, pill); pill.layoutPositioning = 'ABSOLUTE'; pill.x = tabs.findIndex(t => t[0] === sel) * 96 + 20; pill.y = 6;
    return f;
  };
  asSet(['Home', 'Reports'].map(bar), 'Test navigation', 'Motion test only. One pill that slides.', 2, 40, 340, lib);

  // 3. Screens
  const copy = (from, name) => { const f = SC[from].clone(); f.name = name; return f; };
  const tab = (from, name) => { const f = copy(from, name), old = f.children.find(n => n.name === 'Navigation bar'), at = f.children.indexOf(old); old.remove(); f.insertChild(at, inst('Test navigation', 'Selected=' + from, {}, 'Navigation bar')); return f; };
  const sheetAway = name => { const f = copy('Filter by bank', name); f.children.find(n => n.name === 'Scrim').opacity = 0; f.children.find(n => n.name === 'Sheet').y = f.height; return f; };
  const chartScreen = screen('Test chart screen', { top: [inner('Chart draws itself')], body: [pad([inst('Test chart', 'Drawn=No', {}, 'Chart')])] });
  const still = screen('Test chart finished', { top: [inner('Chart draws itself')], body: [pad([inst('Test chart', 'Drawn=Yes', {}, 'Chart')])] });
  section(pgApp, '9 Motion test', [chartScreen, still, copy('Transactions', 'Test list'), sheetAway('Test sheet, opening'), copy('Filter by bank', 'Test sheet'), sheetAway('Test sheet, closing'), tab('Home', 'Test Home'), tab('Reports', 'Test Reports')], 8);
  link2({ from: 'Test chart screen', name: 'Chart', on: 'click', to: 'Test chart finished', move: 'instant' });
  link2({ from: 'Test chart finished', name: 'Chart', on: 'click', to: 'Test chart screen', move: 'instant' });
  link2({ from: 'Test list', name: 'Bank filter', on: 'click', to: 'Test sheet, opening', move: 'instant' });
  link2({ from: 'Test sheet, opening', on: 'delay', delay: 1, to: 'Test sheet', move: 'sheet' });
  link2({ from: 'Test sheet', name: 'Scrim', on: 'click', to: 'Test sheet, closing', move: 'leave' });
  link2({ from: 'Test sheet, closing', on: 'delay', delay: 1, to: 'Test list', move: 'instant' });
  link2({ from: 'Test Home', path: ['Navigation bar', 'Reports'], on: 'click', to: 'Test Reports', move: 'tab' });
  link2({ from: 'Test Reports', path: ['Navigation bar', 'Home'], on: 'click', to: 'Test Home', move: 'tab' });
  packFlow('Test 1, chart', 'Test chart screen'); packFlow('Test 2, sheet', 'Test list'); packFlow('Test 3, tabs', 'Test Home');
  packEdit('remove-empty-tap-areas');
});
