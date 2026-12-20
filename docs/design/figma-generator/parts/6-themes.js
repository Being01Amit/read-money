// ---------------------------------------------------------------- 6. Dark theme, full-length views and size checks
const fullLength = f => { const vp = f.findOne(n => n.name === 'Scroll area'); if (vp) { vp.layoutSizingVertical = 'HUG'; f.layoutSizingVertical = 'HUG'; } for (const n of f.children) if (n.layoutPositioning === 'ABSOLUTE' && n.name === 'Add payment') n.y = f.height - 88 - 16 - 56; return f; };
const copyOf = (name, suffix, full) => { const c = SC[name].clone(); c.name = name + suffix; return full ? fullLength(c) : c; };
const recolour = f => { // swaps every light colour link for the dark one with the same name
  const swap = list => list.map(p => { const b = p.boundVariables && p.boundVariables.color, v = b && VID[b.id], d = v && VD[v.name]; return d ? paintOf(d, p.opacity == null || p.opacity === 1 ? undefined : p.opacity) : p; });
  for (const n of [f].concat(f.findAll(() => true))) { if ('fills' in n && Array.isArray(n.fills) && n.fills.length) n.fills = swap(n.fills); if ('strokes' in n && Array.isArray(n.strokes) && n.strokes.length) n.strokes = swap(n.strokes); }
  return f;
};
const widen = (f, w) => { // shows the same screen on a narrower or wider phone
  const tracks = f.findAll(n => /track$/i.test(n.name) && n.paddingRight != null).map(n => [n, n.width, n.paddingRight]); for (const [n] of tracks) n.paddingRight = 0; f.resize(w, f.height); f.layoutSizingVertical = 'HUG';
  const go = n => { if (!n.children || n.type === 'INSTANCE') return; for (const k of n.children) { if (n.layoutMode === 'VERTICAL' && k.layoutPositioning !== 'ABSOLUTE' && k.type !== 'TEXT' && k.width >= 350 && k.layoutSizingHorizontal === 'FIXED') k.layoutSizingHorizontal = 'FILL'; go(k); } }; go(f);
  const now = tracks.map(([n]) => n.width); tracks.forEach(([n, was, p], i) => { if (was > 0) n.paddingRight = p * now[i] / was; }); for (const n of f.children) if (n.layoutPositioning === 'ABSOLUTE') n.x = w - 16 - n.width; return f;
};
async function buildThemes() {
  const main = ['Home', 'Transactions', 'Payment, Highway Fuels', 'Add payment, filled', 'Review 3, same payment?', 'Reports', 'Category, Groceries', 'Accounts', 'Accounts, apps, more detail'];
  const dark = []; for (const n of main) dark.push(recolour(copyOf(n, ', dark', n !== 'Add payment, filled')));
  const sheetDark = recolour(copyOf('Filter by category, Groceries chosen', ', dark')); dark.push(sheetDark);
  section(pgApp, '4.12 Dark theme, full length', dark, 5);
  section(pgApp, '4.13 Light theme, full length', ['Home', 'Payment, Highway Fuels', 'Reports', 'Accounts', 'Accounts, apps, more detail', 'Alert sources'].map(n => copyOf(n, ', full length', 1)), 6);
}
// Text at 200%: rows stop being side by side and stack instead
const big = (s, st, c, o = {}) => { const t = T(s, st, c, o); const z = S[st].fontSize, k = z <= 16 ? 2 : z <= 22 ? 1.6 : 1.3; waiting.pop(); t.fontSize = Math.round(z * k); t.lineHeight = { unit: 'PIXELS', value: Math.round(S[st].lineHeight.value * k) }; return t; };
async function buildSizes() {
  const frames = []; for (const n of ['Home', 'Accounts', 'Reports']) for (const w of [360, 412]) frames.push(widen(copyOf(n, ', ' + w + ' wide', 1), w));
  const q = PERIOD.Month, hd = q.banks.find(b => b.name === 'HDFC Bank'), kb = q.banks.find(b => b.name === 'Kotak Bank');
  const wrapText = (...a) => [big(...a), 'F']; const barBig = (label, value, frac, tone) => F(label, 'V', { w: 352, gap: 4 }, [F('Line', 'H', { w: 352, al: 'CENTER' }, [wrapText(label, 'Label/Small', 'text/secondary'), big(value, 'Figures/Small')]), (() => { const r = rect(40, 16, tone); r.name = 'Bar'; const t = F('Track', 'H', { bg: 'chart/track', w: 352, h: 16 }, [[r, 'F']]); t.paddingRight = Math.round(352 * (1 - frac)); return t; })()]);
  const rowBig = (g, t, d, a) => F(t, 'V', { w: 384, p: [16], gap: 4 }, [F('Line', 'H', { w: 352, gap: 12 }, [ic(g, 'text/ink', 32), wrapText(t, 'Body/Large strong')]), wrapText(d, 'Body/Small', 'text/secondary'), big(a, 'Figures/Row')]);
  const shell = (name, title, body) => F(name, 'V', { bg: 'bg/page', w: 384 }, [inst('Status bar'), F('Title', 'H', { w: 384, p: [8, 4, 8, 16], al: 'CENTER' }, [wrapText(title, 'Title/Screen'), iconProp(inst('Icon button', 'State=Default'), 'settings')])].concat(body, [inst('Navigation bar', 'Selected=' + (title === 'Accounts' ? 'Accounts' : 'Home'))]));
  frames.push(shell('Home, text at 200%', 'Read Money', [pad([wrapText('3 payments to review', 'Body/Small'), wrapText('Review', 'Label/Medium', 'text/attention')], { p: [16], bg: 'bg/attention-soft' }), band('Overview', [pad([wrapText('Spent, 1–15 December', 'Body/Small', 'text/secondary'), big(inr(q.spent), 'Amount/Hero', 'text/ink'), wrapText(diffText(q.spent - q.before, q.vs), 'Body/Small'), inst('Month strip', 'Data=All spending'), line(0, 352), wrapText('Received', 'Body/Small', 'text/secondary'), big(plus(q.received), 'Amount/Large', 'text/in'), wrapText('Net', 'Body/Small', 'text/secondary'), big(plus(q.received - q.spent), 'Amount/Large')])]), F('Head', 'V', { w: 384, p: [16] }, [wrapText('Recent payments', 'Title/Section')]), band('Recent', ruled([rowBig('uncategorised', 'NTB', '14:10, Kotak card', '₹335'), rowBig('food', 'Nandini Tiffins', '13:04, Kotak card, Google Pay', '₹220')], 16))]));
  const srcBig = s => F(s.name, 'V', { w: 384, p: [16], gap: 8 }, [F('Line', 'H', { w: 352, gap: 12 }, [inst('Source badge', 'Source=' + s.name), wrapText(s.name, 'Body/Large strong')]), wrapText(s.share + '% of spending', 'Body/Small', 'text/secondary'), barBig('Payments', String(s.count), s.count / kb.count, 'chart/previous'), barBig('Money', inr(s.spent), s.spent / hd.spent, 'chart/spend')]);
  const pill = (t, on) => F(t, 'H', { w: 352, p: [12, 16], r: 'surface', bg: on ? 'bg/ink' : 'bg/surface', st: on ? null : 'border/strong' }, [wrapText(t, 'Label/Medium', on ? 'text/on-ink' : 'text/primary')]);
  frames.push(shell('Accounts, text at 200%', 'Accounts', [pad([pill('Banks and cards', 1), pill('Payment apps'), pill('Month: 1–15 December', 0)], { p: [8, 16, 16, 16], gap: 8 }), band('Headline', ruled([pad([wrapText('Used most', 'Body/Small', 'text/secondary'), wrapText(kb.name + ', ' + kb.count + ' payments', 'Body/Large strong')], { gap: 4 }), pad([wrapText('Most money', 'Body/Small', 'text/secondary'), wrapText(hd.name + ', ' + inr(hd.spent), 'Body/Large strong')], { gap: 4 })], 16)), gap(16), band('Sources', ruled([srcBig(hd), srcBig(kb)], 16))]));
  section(pgApp, '4.14 Size checks', frames, 4);
}
