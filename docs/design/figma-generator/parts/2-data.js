// ---------------------------------------------------------------- 2. Sample payments and report rules
// Made-up data. Rules: spending is expenses minus refunds, moves and held items are left out,
// and unfinished periods compare the same days.
const KEYS = ['date', 'time', 'type', 'amount', 'who', 'cat', 'acc', 'app', 'method', 'status', 'note', 'to'];
const PAY = ROWS.map(r => Object.fromEntries(r.map((v, i) => [KEYS[i], v])));
const BANKS = ['Kotak Bank', 'HDFC Bank', 'Kotak RuPay card', 'Indian Overseas Bank', 'Cash'], APPS = ['Google Pay', 'Paytm', 'Samsung Pay', 'Without an app', 'App not known'];
const CATS = { 'Food and drink': 'food', Groceries: 'groceries', Travel: 'travel', Bills: 'bills', Shopping: 'shopping', Health: 'health', Entertainment: 'entertainment', Home: 'house', Uncategorised: 'uncategorised' };
const grp = n => { const s = String(Math.abs(Math.round(n))); if (s.length <= 3) return s; return s.slice(0, -3).replace(/\B(?=(\d{2})+(?!\d))/g, ',') + ',' + s.slice(-3); };
const inr = n => (n < 0 ? '−₹' : '₹') + grp(n), plus = n => (n > 0 ? '+₹' : n < 0 ? '−₹' : '₹') + grp(n);
const many = (n, w) => n + ' ' + w + (n === 1 ? '' : 's');
const MON = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'], DOW = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const dt = s => new Date(s + 'T00:00:00Z'), longDay = s => DOW[dt(s).getUTCDay()] + ' ' + +s.slice(8) + ' ' + MON[+s.slice(5, 7) - 1], shortDay = s => +s.slice(8) + ' ' + MON[+s.slice(5, 7) - 1].slice(0, 3);
const TODAY = '2026-12-15';
const headDay = s => s === TODAY ? 'Today, ' + longDay(s) : s === '2026-12-14' ? 'Yesterday, ' + longDay(s) : longDay(s);
const counted = PAY.filter(p => p.status !== 'Held' && p.type !== 'Transfer');
const spend = p => p.type === 'Expense' ? p.amount : p.type === 'Refund' ? -p.amount : 0;
const got = p => p.type === 'Income' ? p.amount : 0;
const sum = (l, f) => l.reduce((a, x) => a + f(x), 0);
const median = l => { const s = l.slice().sort((a, b) => a - b), m = s.length >> 1; return s.length ? (s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2) : 0; };
const within = (a, b) => counted.filter(p => p.date >= a && p.date <= b);
const shares = l => { const t = sum(l, x => x.spent); if (!t) return l; const f = l.map(x => x.spent * 100 / t), r = f.map(Math.floor); let left = 100 - sum(r, x => x); f.map((v, i) => [v - r[i], i]).sort((a, b) => b[0] - a[0]).slice(0, left).forEach(q => r[q[1]]++); return l.map((x, i) => Object.assign({}, x, { share: r[i] })); };
const split = (l, key, names) => shares(names.map(n => { const x = l.filter(p => p[key] === n), e = x.filter(p => p.type === 'Expense'); return { name: n, count: e.length, spent: sum(x, spend), received: sum(x, got), usual: median(e.map(p => p.amount)) }; }));
const eachDay = (a, b) => { const o = []; for (let d = dt(a); d <= dt(b); d.setUTCDate(d.getUTCDate() + 1)) o.push(d.toISOString().slice(0, 10)); return o; };
const PERIOD = {
  Day: { a: '2026-12-15', b: '2026-12-15', c: '2026-12-14', d: '2026-12-14', label: 'Tuesday 15 December', vs: 'yesterday', now: 'Today', was: 'Yesterday', title: 'the day' },
  Week: { a: '2026-12-14', b: '2026-12-15', c: '2026-12-07', d: '2026-12-08', label: '14–15 December', vs: 'last Monday and Tuesday', now: '14–15 Dec', was: '7–8 Dec' },
  Month: { a: '2026-12-01', b: '2026-12-15', c: '2026-11-01', d: '2026-11-15', label: '1–15 December 2026', vs: '1–15 November', now: '1–15 Dec', was: '1–15 Nov' },
  Custom: { a: '2026-12-01', b: '2026-12-10', c: '2026-11-21', d: '2026-11-30', label: '1–10 December 2026', vs: '21–30 November', now: '1–10 Dec', was: '21–30 Nov' },
  November: { a: '2026-11-01', b: '2026-11-30', c: '2026-10-01', d: '2026-10-31', label: 'November 2026', vs: null, now: 'November', was: 'October' }
};
for (const k in PERIOD) { const q = PERIOD[k], l = within(q.a, q.b), e = within(q.c, q.d); q.list = l; q.spent = sum(l, spend); q.received = sum(l, got); q.before = sum(e, spend); q.count = l.filter(p => p.type === 'Expense').length; q.review = l.filter(p => p.status === 'Needs review'); const old = split(e, 'cat', Object.keys(CATS)); q.cats = split(l, 'cat', Object.keys(CATS)).map(c => Object.assign(c, { before: old.find(o => o.name === c.name).spent })).sort((x, y) => y.spent - x.spent); q.banks = split(l, 'acc', BANKS); q.apps = split(l, 'app', APPS); q.moves = PAY.filter(p => p.type === 'Transfer' && p.date >= q.a && p.date <= q.b); }
const diffText = (n, vs) => n === 0 ? 'The same as ' + vs : inr(Math.abs(n)) + (n > 0 ? ' more than ' : ' less than ') + vs;
const bankShort = { 'Kotak RuPay card': 'Kotak card' };
// ---------------------------------------------------------------- Payment rows
const rowOf = (p, o = {}) => {
  const kind = { Expense: 'Money out', Income: 'Money in', Transfer: 'Moved', Refund: 'Refund' }[p.type]; const bank = bankShort[p.acc] || p.acc, when = o.date ? shortDay(p.date) : p.time;
  const detail = o.detail || (p.type === 'Transfer' ? when + ', from ' + bank + '. Not spending' : p.type === 'Refund' ? when + ', refund to ' + bank : [when, bank, ['Google Pay', 'Paytm', 'Samsung Pay'].includes(p.app) ? p.app : null].filter(Boolean).join(', '));
  const amt = (p.type === 'Income' || p.type === 'Refund' ? '+' : '') + inr(p.amount); const tag = p.status === 'Needs review' ? 'Needs review' : p.status === 'Held' ? 'On hold' : null;
  const i = inst('Transaction row', 'Kind=' + kind, { Title: p.who, Detail: detail, Amount: amt, 'Show tag': !!tag }, p.who + ' ' + amt + (tag === 'On hold' ? ', on hold' : ''));
  const ci = i.findOne(n => n.name === 'Category icon'); iconProp(ci, p.type === 'Expense' ? CATS[p.cat] : p.type === 'Transfer' ? 'transfer' : p.type === 'Refund' ? 'refund' : p.cat === 'Salary' ? 'salary' : 'income'); glyph(ci, p.type === 'Transfer' ? 'text/secondary' : p.type === 'Expense' ? 'text/ink' : 'text/in'); if (tag) i.findOne(n => n.name === 'Tag').setProperties({ Kind: tag }); return i;
};
const dayList = (rows, o = {}) => { const days = [...new Set(rows.map(p => p.date))].sort().reverse(); return days.flatMap(d => { const l = rows.filter(p => p.date === d).sort((a, b) => a.time < b.time ? 1 : -1); const total = o.inward ? '+' + inr(sum(l, p => p.amount)) : inr(sum(l.filter(p => p.status !== 'Held'), spend)); return [inst('Day header', null, { Day: headDay(d), Total: total }, headDay(d)), band('Payments, ' + shortDay(d), ruled(l.map(p => rowOf(p))))]; }); };
