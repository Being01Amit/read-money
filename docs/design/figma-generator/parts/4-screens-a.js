// ---------------------------------------------------------------- 4. Screens: transactions, details, add, review
const pay = (who, date) => { const p = PAY.find(q => q.who === who && (!date || q.date === date)); if (!p) throw new Error('No sample payment for ' + who); return p; };
const chipRow = sel => F('Filters', 'H', { gap: 8, w: 352, p: [6, 0], wrap: 8 }, ['Category', 'Bank', 'App', 'Dates'].map(k => inst('Filter chip', 'State=' + (sel[k] ? 'Selected' : 'Default'), { Label: sel[k] || k, 'Opens a list': false, 'Can be removed': !!sel[k] }, k + ' filter')));
const totals = (a, b) => F('Result summary', 'H', { w: 384, p: [4, 16, 12, 16], al: 'CENTER' }, [[T(a, 'Body/Large strong'), 'F'], T(b, 'Figures/Row', 'text/ink')]);
const TX = (name, o) => screen(name, { nav: 'Transactions', fab: true, bottom: 96, snack: o.snack, body: o.body, top: [tabTop('Transactions'), F('Filters area', 'V', { w: 384, p: [0, 16, 8, 16], gap: 8 }, [inst('Direction switch', 'Selected=' + (o.dir || 'All'), {}, 'Direction switch'), chipRow(o.sel || {})]), o.sum ? totals(o.sum[0], o.sum[1]) : null].filter(Boolean) });
const spentIn = l => l.filter(p => p.type === 'Expense');
async function buildTransactions() {
  const s = pgApp.children.find(n => n.type === 'SECTION' && n.name === '4.2 Transactions');
  for (const f of s.children.slice()) if (f.getSharedPluginData(NS, MARK)) f.remove();
  const m = PERIOD.Month.list, c = PERIOD.Custom, google = spentIn(m).filter(p => p.app === 'Google Pay'), sat = PAY.filter(p => p.date === '2026-12-12' && p.who !== 'Highway Fuels');
  const added = { date: TODAY, time: '15:20', type: 'Expense', amount: 60, who: 'Food and drink', cat: 'Food and drink', acc: 'Cash', app: 'Without an app', status: 'Confirmed' };
  const recent = PAY.filter(p => p.date >= '2026-12-12');
  const extra = [
    TX('Transactions, 1 to 10 December', { sel: { Dates: '1–10 December' }, sum: [many(c.count, 'payment'), inr(c.spent)], body: dayList(PAY.filter(p => p.date >= c.a && p.date <= c.b)) }),
    TX('Transactions, Google Pay', { sel: { App: 'Google Pay' }, sum: [many(google.length, 'payment') + ', 1–15 December', inr(sum(google, spend))], body: dayList(google) }),
    TX('Transactions, payment added', { body: dayList([added].concat(recent)), snack: ['₹60 added', 'Undo'] }),
    TX('Transactions, payment deleted', { sel: { Dates: '12 December' }, sum: [many(sat.length, 'payment'), inr(sum(sat, spend))], body: dayList(sat), snack: ['Highway Fuels, ₹1,650 deleted', 'Undo'] })
  ];
  for (const f of extra) { f.setSharedPluginData(NS, MARK, '1'); s.appendChild(f); }
  // Repair: say which days a filtered total covers
  for (const n of ['Transactions, Groceries', 'Transactions, HDFC Bank', 'Transactions, app not known']) { const f = s.children.find(x => x.name === n); const r = f && f.findOne(x => x.name === 'Result summary'); const t = r && r.children[0]; if (t && t.type === 'TEXT' && !/December/.test(t.characters)) t.characters = t.characters + ', 1–15 December'; }
  for (const f of s.children) SC[f.name] = f; grid(s, 6);
}
const bankIcon = a => a === 'Cash' ? 'cash' : /card/.test(a) ? 'card' : 'bank';
const detail = (name, p, o) => {
  const typ = { Expense: 'Spent', Income: 'Received' }[p.type]; const body = [pad([F('Amount and type', 'V', { w: 352 }, [T(p.who, 'Title/Section'), T(inr(p.amount), 'Amount/Hero', 'text/ink', { n: 'Amount' }), T((p.date === TODAY ? 'Today, ' : '') + longDay(p.date) + ' 2026, ' + p.time, 'Body/Large', 'text/secondary')]), o.review ? inst('Status tag', 'Kind=Needs review') : null], { p: [8, 16, 16, 16] }),
    band('Details', ruled([li(o.cat || p.cat, 'Category', CATS[o.cat || p.cat], 'Arrow', null, 'Category'), li(typ, 'Type', 'list', 'Arrow', null, 'Type'), li(o.from, 'Paid from', bankIcon(p.acc), 'Arrow', null, 'Paid from'), li(p.app, 'Paid with', 'tap', 'Arrow', null, 'Paid with'), li('Add a note', 'Note', 'edit', 'Arrow', null, 'Note')], 56)),
    o.last ? gap(12) : null, o.last ? band('Earlier here', [li(o.last, 'Last time here', 'recurring')]) : null,
    head('Why this was recorded'), band('Why', [pad([[T(o.why, 'Body/Large'), 'F']].concat(o.alerts.map(a => inst('Original alert', null, { From: a[0], Message: a[1] }))).concat([T('Reference ' + o.ref, 'Body/Small', 'text/secondary')]))]),
    head('Is something wrong?'), band('Fix', ruled([li('This was a move between my accounts', 'It will no longer count as spending', 'transfer', 'Arrow'), li('Link a refund', 'Subtract money that came back', 'refund', 'Arrow'), li('This is not a payment', 'Ignore this alert and others like it', 'close', 'Arrow')], 56))];
  return screen(name, { top: [inner('Payment', { a: 'edit', b: 'delete' })], body, snack: o.snack });
};
const PRI = { from: 'Kotak Bank, 4021', why: 'The amount and direction were clear. Priya S. is a person, so the app cannot know what the payment was for.', alerts: [['SMS from KOTAKB, 11:30', 'Sent Rs.280.00 from Kotak Bank AC X4021 to priya.s@sample on 15-12-26.']], ref: '000012151130, made up' };
async function buildDetails() {
  const fuel = pay('Highway Fuels', '2026-12-12'), pr = pay('Priya S.'); const last = PAY.filter(p => p.who === 'Highway Fuels' && p.date < fuel.date).pop();
  const priya = (n, o = {}) => detail(n, pr, Object.assign({}, PRI, o));
  const cats = ['Food and drink', 'Groceries', 'Travel', 'Shopping', 'Bills', 'Health', 'Entertainment', 'Home'];
  const choose = (n, sel) => sheet(priya(n, { review: 1 }), [inst('Sheet header', null, { Title: 'Category for Priya S.', Action: 'New category' }), F('Choices', 'V', { w: 384 }, cats.map(c => inst('Choice row', 'Type=One, Selected=' + (c === sel ? 'Yes' : 'No'), { Label: c, 'Show count': false }, c))), F('Sheet button', 'V', { w: 384, p: [12, 16] }, [[btn('Primary', 'Save', 'Save', sel ? 'Default' : 'Disabled'), 'F']])]);
  const remember = sheet(priya('Remember category', { review: 1 }), [inst('Sheet header', null, { Title: 'Use this every time?', 'Show action': false }), pad([[T('Put payments to Priya S. under Food and drink from now on? You can still change any single payment.', 'Body/Large', 'text/secondary'), 'F'], [btn('Primary', 'From now on'), 'F'], [btn('Secondary', 'Only this payment'), 'F']], { p: [0, 16, 12, 16] })]);
  section(pgApp, '4.3 Payment details', [detail('Payment, Highway Fuels', fuel, { from: 'HDFC Bank debit card, 1190', last: inr(last.amount) + ' on ' + longDay(last.date).split(' ').slice(1).join(' '), why: 'Two alerts describe this payment. The amount, direction and card were clear, so it was saved without asking.', alerts: [['SMS from HDFCBK, 18:40', 'Spent Rs.1650.00 From HDFC Bank Card x1190 At HIGHWAY FUELS On 2026-12-12:18:40.'], ['Samsung Wallet, 18:40', '₹1,650.00 paid to Highway Fuels']], ref: '000012121840, made up' }),
    priya('Payment, Priya S.', { review: 1 }), choose('Change category'), choose('Change category, Food and drink chosen', 'Food and drink'), remember, priya('Payment, Priya S., category changed', { cat: 'Food and drink', snack: ['Saved under Food and drink', 'Undo'] })]);
}
const catChips = (list, sel) => F('Category choices', 'H', { w: 352, gap: 8, wrap: 8 }, list.map(c => inst('Filter chip', 'State=' + (c === sel ? 'Selected' : 'Default'), { Label: c, 'Opens a list': c === 'All categories' }, c)));
const caret = () => { const r = rect(2, 36, 'bg/ink'); r.name = 'Cursor'; return r; };
const form = (name, o) => screen(name, {
  top: [inner(o.title, { close: 1 })],
  body: [pad([inst('Type switch', 'Selected=Spent'), F('Amount entry', 'V', { w: 352, gap: 4 }, [T('Amount', 'Label/Medium', o.err ? 'text/error' : 'text/secondary'), F('Amount line', 'H', { gap: 4, al: 'CENTER' }, [T(o.amt, 'Amount/Hero', o.ph ? 'text/secondary' : 'text/ink', { n: 'Amount' }), o.edit ? null : caret()]), o.err ? T(o.err, 'Body/Small', 'text/error', { n: 'Error' }) : null]), T('Category', 'Label/Medium', 'text/secondary'), catChips(['Food and drink', 'Groceries', 'Travel', 'Shopping', 'All categories'], o.cat)], { p: [4, 16, 16, 16] }), band('More details', ruled(o.rows.map(r => li(r[0], r[1], r[2], 'Arrow', null, r[1].split('.')[0])), 56))],
  foot: [F('Save area', 'V', { w: 384, p: [12, 16] }, [[btn('Primary', o.save, 'Save'), 'F']]), o.edit ? null : inst('Number keypad')].filter(Boolean)
});
async function buildAdd() {
  const more = [['Cash', 'Paid from. Last one you used', 'cash'], ['Today, 15:20', 'When', 'calendar'], ['Add a shop or note', 'Shop and note', 'edit']];
  section(pgApp, '4.4 Add and edit', [form('Add payment', { title: 'Add payment', amt: '₹0', ph: 1, save: 'Save', rows: more }), form('Add payment, filled', { title: 'Add payment', amt: '₹60', cat: 'Food and drink', save: 'Save', rows: more }), form('Add payment, amount missing', { title: 'Add payment', amt: '₹0', ph: 1, err: 'Enter an amount above zero', cat: 'Food and drink', save: 'Save', rows: more }),
    form('Edit payment', { title: 'Edit payment', edit: 1, amt: '₹1,650', cat: 'Travel', save: 'Save changes', rows: [['Highway Fuels', 'Shop', 'shopping'], ['HDFC Bank debit card, 1190', 'Paid from', 'card'], ['Samsung Pay', 'Paid with', 'tap'], ['Saturday 12 December, 18:40', 'When', 'calendar'], ['Add a note', 'Note', 'edit']] })]);
}
async function buildReview() {
  const rev = (name, n, body, btns) => screen(name, { top: [inner('Review ' + n + ' of 3')], body, foot: [F('Actions', 'V', { w: 384, p: [12, 16], gap: 8 }, btns.map(b => [b, 'F']))] });
  const big = (p, sub) => pad([F('Understood', 'V', { w: 352 }, [T(p.who, 'Title/Section'), T(inr(p.amount), 'Amount/Hero', 'text/ink', { n: 'Amount' }), [T(sub, 'Body/Large', 'text/secondary'), 'F']])], { p: [8, 16, 16, 16] });
  const list = ['Food and drink', 'Groceries', 'Travel', 'Shopping', 'Health', 'All categories'];
  const one = (n, sel) => rev(n, 1, [big(pay('Priya S.'), 'Today, 11:30, from Kotak Bank with Google Pay'), band('Question', [pad([T('What was this for?', 'Title/Section'), catChips(list, sel)])]), gap(12), pad([inst('Original alert', null, { From: PRI.alerts[0][0], Message: PRI.alerts[0][1] })], { p: [0, 16] })], [btn('Primary', sel ? 'Confirm' : 'Confirm without a category', 'Confirm'), btn('Secondary', 'Edit details'), btn('Text', 'Not a payment')]);
  const two = (n, v) => rev(n, 2, [big(pay('NTB'), 'Today, 14:10, from Kotak RuPay card. App not known'), band('Question', [pad([T('What shop is this?', 'Title/Section'), [T('Kotak shortens shop names to a few letters.', 'Body/Large', 'text/secondary'), 'F'], inst('Text field', 'State=' + (v ? 'Filled' : 'Empty'), { Label: 'Shop name', Value: v || 'Type the shop’s name', Help: 'Used for NTB from now on' }, 'Shop name')])]), gap(12), pad([inst('Original alert', null, { From: 'SMS from KOTAKB, 14:10', Message: 'Rs.335.00 spent via Kotak Credit Card XX7783 at NTB on 15-Dec-26.' })], { p: [0, 16] })], [btn('Primary', v ? 'Confirm' : 'Confirm as NTB', 'Confirm'), btn('Secondary', 'Edit details'), btn('Text', 'Not a payment')]);
  const half = (h, p) => F(h, 'V', { w: 352, gap: 4 }, [T(h, 'Label/Medium', 'text/secondary'), F('Line', 'H', { w: 352, al: 'CENTER' }, [[F('Text', 'V', {}, [T(p.who, 'Body/Large strong'), T(p.time + ', Kotak card, Google Pay', 'Body/Small', 'text/secondary')]), 'F'], T(inr(p.amount), 'Figures/Row')])]);
  const nt = PAY.filter(p => p.who === 'Nandini Tiffins' && p.date === TODAY), a = nt.find(p => p.status !== 'Held'), b = nt.find(p => p.status === 'Held');
  const three = rev('Review 3, same payment?', 3, [pad([T('Is this one payment or two?', 'Title/Section'), [T('Two alerts, the same shop and amount, two minutes apart. The second is left out of your totals until you choose.', 'Body/Large', 'text/secondary'), 'F']], { p: [8, 16, 16, 16] }), band('Pair', [pad([half('Already counted', a)]), line(16), pad([half('On hold', b)])]), gap(12), pad([inst('Original alert', null, { From: 'Google Pay, 13:06', Message: '₹220.00 paid to Nandini Tiffins' })], { p: [0, 16] })], [btn('Primary', 'Same payment, count once', 'Same payment'), btn('Secondary', 'Two payments, count both', 'Two payments'), btn('Text', 'Not a payment')]);
  const done = screen('Review, all caught up', { top: [inner('Review')], body: [F('Empty', 'V', { w: 384, al: 'CENTER', p: [48, 0] }, [inst('Empty state', null, { Title: 'All caught up', Body: 'New payments that need a check will appear here.' })])] });
  section(pgApp, '4.5 Review', [one('Review 1, what was it for?'), one('Review 1, category chosen', 'Food and drink'), two('Review 2, name the shop'), two('Review 2, shop named', 'New Town Bakery'), three, done]);
}
