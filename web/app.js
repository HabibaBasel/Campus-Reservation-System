'use strict';

const state = { token: localStorage.getItem('token'), me: null, now: null, notes: [] };
const $ = (s, el = document) => el.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const DAYS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
const pad = n => String(n).padStart(2, '0');
const timeOf = iso => iso.slice(11, 16);
const dateOf = iso => iso.slice(0, 10);
const niceDate = iso => { const d = new Date(iso.slice(0, 10) + 'T00:00'); return `${DAYS[d.getDay()]} ${d.getDate()} ${MONTHS[d.getMonth()]}`; };
const when = (s, e) => `${niceDate(s)}, ${timeOf(s)} - ${timeOf(e)}`;
const label = st => st.replace('_', ' ').toLowerCase().replace(/^./, c => c.toUpperCase());
const isAdmin = () => state.me.role === 'ADMIN';

async function api(path, params = {}) {
  const res = await fetch('/api/' + path, {
    method: 'POST',
    headers: { 'X-Token': state.token || '', 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams(params)
  });
  const type = res.headers.get('content-type') || '';
  const body = type.includes('json') ? await res.json() : await res.text();
  if (res.status === 401 && path !== 'login') { logout(); throw new Error('Please sign in'); }
  if (!res.ok) { const e = new Error(body.error || 'Request failed'); e.conflict = body.conflict; throw e; }
  return body;
}

function toast(msg, bad) {
  const t = $('#toast');
  t.textContent = msg;
  t.className = 'show' + (bad ? ' bad' : '');
  clearTimeout(toast.t);
  toast.t = setTimeout(() => t.className = '', 3200);
}
const guard = fn => async (...a) => { try { await fn(...a); } catch (e) { toast(e.message, true); } };

function modal(title, body, onSubmit, submitLabel = 'Save') {
  const root = $('#modal-root');
  root.innerHTML = `<div class="back"><form class="modal"><h2>${esc(title)}</h2>${body}
    <div class="actions"><button type="button" class="btn" data-close>Cancel</button>
    ${onSubmit ? `<button class="btn primary">${esc(submitLabel)}</button>` : ''}</div></form></div>`;
  const form = $('form', root);
  form.addEventListener('click', e => { if (e.target.dataset.close !== undefined) closeModal(); });
  $('.back', root).addEventListener('mousedown', e => { if (e.target.classList.contains('back')) closeModal(); });
  form.addEventListener('submit', guard(async e => {
    e.preventDefault();
    if (onSubmit) await onSubmit(Object.fromEntries(new FormData(form)), form);
  }));
  return form;
}
const closeModal = () => { $('#modal-root').innerHTML = ''; };

function logout() {
  localStorage.removeItem('token');
  state.token = null; state.me = null;
  renderLogin();
}

const ROLES = [['STUDENT', 'Student'], ['TA', 'Teaching assistant'], ['FACULTY', 'Faculty'], ['STAFF', 'Staff'], ['ADMIN', 'Administrator']];
const DEMO = [['sara', 'Student'], ['omar', 'Student, no training'], ['mona', 'Teaching assistant'], ['hassan', 'Faculty'], ['hany', 'Staff, safety officer'], ['admin', 'Administrator']];

function renderLogin() {
  $('#app').innerHTML = `<div class="login"><section class="hero"><div class="logo">${LOGO}</div>
    <h1>Campus Facilities and Equipment Reservation</h1>
    <p>Study rooms, laboratories, meeting spaces and shared equipment.</p></section>
    <section class="panel"><form id="login"><h2>Sign in</h2>
    <div class="field"><label>Username</label><input name="username" autocomplete="username" required></div>
    <div class="field"><label>Password</label><input name="password" type="password" autocomplete="current-password" required></div>
    <div class="err" id="err"></div>
    <button class="btn primary" style="width:100%;padding:10px">Sign in</button>
    <div class="accounts"><div class="cap">Accounts (password 1234)</div>
    ${DEMO.map(([u, r]) => `<button type="button" data-user="${u}"><b>${u}</b><span class="muted">${r}</span></button>`).join('')}</div>
  </form></section></div>`;
  const f = $('#login');
  f.addEventListener('click', e => { const b = e.target.closest('[data-user]'); if (b) { f.username.value = b.dataset.user; f.password.value = '1234'; } });
  f.addEventListener('submit', async e => {
    e.preventDefault();
    try {
      const r = await api('login', { username: f.username.value, password: f.password.value });
      state.token = r.token; state.me = r.user;
      localStorage.setItem('token', r.token);
      boot();
    } catch (err) { $('#err').textContent = err.message; }
  });
}

const ICON = {
  dashboard: '<rect x="3" y="3" width="7" height="9" rx="1"/><rect x="14" y="3" width="7" height="5" rx="1"/><rect x="14" y="12" width="7" height="9" rx="1"/><rect x="3" y="16" width="7" height="5" rx="1"/>',
  resources: '<circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/>',
  schedule: '<rect x="3" y="5" width="18" height="16" rx="2"/><path d="M8 3v4M16 3v4M3 10h18"/>',
  reservations: '<path d="M9 4h6a1 1 0 0 1 1 1v1H8V5a1 1 0 0 1 1-1z"/><rect x="5" y="6" width="14" height="15" rx="2"/><path d="M9 12h6M9 16h4"/>',
  waitlist: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  calendar: '<path d="M21 12a9 9 0 0 1-15.5 6.2M3 12A9 9 0 0 1 18.5 5.8"/><path d="M18 2v4h-4M6 22v-4h4"/>',
  approvals: '<circle cx="12" cy="12" r="9"/><path d="m8.5 12.5 2.5 2.5 4.5-5"/>',
  catalog: '<path d="M4 21V5l8-2 8 2v16"/><path d="M9 21v-5h6v5M8 9h2M14 9h2M8 13h2M14 13h2"/>',
  reports: '<path d="M4 20V10M10 20V4M16 20v-7M22 20H2"/>',
  manage: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 9h18M8 14h3M8 17h6"/>',
  patterns: '<path d="m12 3 9 5-9 5-9-5 9-5z"/><path d="m3 13 9 5 9-5"/>'
};
const icon = k => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${ICON[k]}</svg>`;
const LOGO = '<svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10 12 4l9 6"/><path d="M5 10v9M19 10v9M9 19v-6M15 19v-6M3 19h18"/></svg>';

const PAGES = [
  ['dashboard', 'Dashboard', 'Overview', null],
  ['resources', 'Find a resource', 'Overview', null],
  ['schedule', 'Daily schedule', 'Overview', null],
  ['reservations', 'My reservations', 'Bookings', null],
  ['waitlist', 'Waitlist', 'Bookings', null],
  ['calendar', 'Calendar sync', 'Bookings', null],
  ['approvals', 'Approvals', 'Review', u => u.role === 'ADMIN' || u.safetyOfficer],
  ['manage', 'Manage bookings', 'Administration', u => u.role === 'ADMIN'],
  ['catalog', 'Catalog', 'Administration', u => u.role === 'ADMIN'],
  ['reports', 'Reports', 'Administration', u => u.role === 'ADMIN'],
  ['patterns', 'Design patterns', 'Project', null]
];

async function boot() {
  if (!state.token) return renderLogin();
  try {
    state.me = await api('me');
  } catch { return renderLogin(); }
  window.addEventListener('hashchange', route);
  route();
}

function labelCells(root) {
  root.querySelectorAll('table.stack').forEach(t => {
    const heads = [...t.querySelectorAll('thead th')].map(h => h.textContent.trim());
    t.querySelectorAll('tbody tr').forEach(tr => [...tr.children].forEach((td, i) => {
      if (heads[i] && td.dataset.label !== heads[i]) td.dataset.label = heads[i];
    }));
  });
}

function tick() {
  if (state.skew === undefined) return;
  const t = new Date(Date.now() + state.skew);
  state.now = `${t.getFullYear()}-${pad(t.getMonth() + 1)}-${pad(t.getDate())}T${pad(t.getHours())}:${pad(t.getMinutes())}`;
  const el = $('.clock');
  if (el) el.textContent = `${niceDate(state.now)}, ${timeOf(state.now)}`;
}
setInterval(tick, 1000);

async function route() {
  if (!state.me) return;
  const id = (location.hash.slice(2) || 'dashboard');
  const pages = PAGES.filter(p => !p[3] || p[3](state.me));
  const page = pages.find(p => p[0] === id) || pages[0];
  const [clock, notes] = await Promise.all([api('clock'), api('notifications')]);
  state.now = clock.now; state.notes = notes;
  state.skew = new Date(clock.now).getTime() - Date.now();
  const unread = notes.filter(n => !n.read).length;
  let nav = '', group = '';
  for (const p of pages) {
    if (p[2] !== group) { group = p[2]; nav += `<div class="group">${group}</div>`; }
    nav += `<a href="#/${p[0]}" class="${p[0] === page[0] ? 'active' : ''}">${icon(p[0])}${p[1]}</a>`;
  }
  $('#app').innerHTML = `<div class="shell"><div class="scrim" id="scrim"></div><aside class="side">
    <div class="brand"><div class="logo">${LOGO}</div><div><b>Campus Reservations</b><small>Facilities and equipment</small></div></div>
    <nav class="nav">${nav}</nav>
    <div class="who"><div class="avatar">${esc(state.me.name.split(' ').filter(w => !w.endsWith('.')).map(w => w[0]).slice(0, 2).join(''))}</div><div><b>${esc(state.me.name)}</b><small>${esc(state.me.roleLabel)}</small></div><button id="logout">Sign out</button></div></aside>
    <div class="main"><header class="top"><div class="top-left"><button class="menu-btn" id="menu" aria-label="Menu"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 7h16M4 12h16M4 17h16"/></svg></button><h1>${page[1]}</h1></div><div class="tools">
      <span class="clock">${niceDate(state.now)}, ${timeOf(state.now)}</span>
      ${unread ? `<span class="badge">${unread} new</span>` : ''}</div></header>
    <div class="page" id="page"></div></div></div>`;
  $('#logout').onclick = logout;
  const shell = $('.shell');
  $('#menu').onclick = () => shell.classList.toggle('open');
  $('#scrim').onclick = () => shell.classList.remove('open');
  $('.nav').onclick = () => shell.classList.remove('open');
  const pageEl = $('#page');
  new MutationObserver(() => labelCells(pageEl)).observe(pageEl, { childList: true, subtree: true });
  await guard(VIEWS[page[0]])($('#page'));
}

const todayStr = () => state.now.slice(0, 10);
const addDays = (s, n) => { const d = new Date(s + 'T00:00'); d.setDate(d.getDate() + n); return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`; };
const pill = st => `<span class="pill ${st}">${label(st)}</span>`;
const table = (heads, rows, empty = 'Nothing to show yet.') => rows.length
  ? `<div class="scroll"><table class="stack"><thead><tr>${heads.map(h => `<th>${h}</th>`).join('')}</tr></thead><tbody>${rows.join('')}</tbody></table></div>`
  : `<div class="empty">${empty}</div>`;

function statusText(r) {
  if (r.status === 'CHANGE_PENDING') return `${pill('CHANGE_PENDING')}<div class="small muted">New time: ${when(r.changeStart, r.changeEnd)}</div>`;
  if (r.status === 'PENDING') return `${pill('PENDING')}<div class="small muted">Waiting for ${r.waitingFor === 'SAFETY' ? 'safety review' : 'admin approval'}</div>`;
  if (r.status === 'REJECTED') return `${pill('REJECTED')}<div class="small muted">${esc(r.note)}</div>`;
  return pill(r.status);
}
function resActions(r, now) {
  const a = [];
  const live = ['PENDING', 'CONFIRMED', 'CHANGE_PENDING'].includes(r.status);
  const editable = r.status === 'PENDING' || r.status === 'CONFIRMED' || (isAdmin() && r.status === 'CHANGE_PENDING');
  if (editable) a.push(`<button class="btn sm" data-act="modify" data-id="${r.id}">Change time</button>`);
  if ((r.status === 'CONFIRMED' || r.status === 'CHANGE_PENDING') && (isAdmin() || (now >= new Date(new Date(r.start + 'Z').getTime() - r.checkInOpens * 60000).toISOString().slice(0, 16) && now <= r.end)))
    a.push(`<button class="btn sm primary" data-act="checkin" data-id="${r.id}">Check in</button>`);
  if (live) a.push(`<button class="btn sm danger" data-act="cancel" data-id="${r.id}">Cancel</button>`);
  return `<div class="row-actions">${a.join('')}</div>`;
}
function bindActions(el, reload) {
  el.addEventListener('click', guard(async e => {
    const b = e.target.closest('[data-act]');
    if (!b) return;
    const id = b.dataset.id, act = b.dataset.act;
    if (act === 'cancel') { if (!confirm('Cancel this reservation?')) return; await api('cancel', { id }); toast('Reservation cancelled'); }
    else if (act === 'checkin') { await api('checkin', { id }); toast('Checked in'); }
    else if (act === 'approve') { await api('approve', { id }); toast('Approved'); }
    else if (act === 'reject') {
      modal('Reject request', `<div class="field"><label>Reason</label><textarea name="reason" rows="3"></textarea></div>`,
        async v => { await api('reject', { id, reason: v.reason }); closeModal(); toast('Request rejected'); reload(); }, 'Reject');
      return;
    }
    else if (act === 'leave') { await api('waitlist/leave', { id }); toast('Removed from waitlist'); }
    else if (act === 'modify') {
      const list = await api('reservations', isAdmin() ? { scope: 'all' } : {});
      const r = list.find(x => x.id === id);
      const needsApproval = !isAdmin() && r.status === 'CONFIRMED';
      modal('Change time - ' + r.resourceName, `${needsApproval ? '<div class="note">Changes to a confirmed reservation need administrator approval. The current time stays valid until then.</div>' : ''}<div class="field"><label>Date</label><input type="date" name="date" value="${dateOf(r.start)}" required></div>
        <div class="cols"><div class="field"><label>Start</label><input type="time" name="start" value="${timeOf(r.start)}" required></div>
        <div class="field"><label>End</label><input type="time" name="end" value="${timeOf(r.end)}" required></div></div>`,
        async v => { const res = await api('modify', { id, ...v }); closeModal(); toast(res.status === 'CHANGE_PENDING' ? 'Change sent for approval' : 'Reservation updated'); reload(); });
      return;
    }
    else if (act === 'book') { openBooking(JSON.parse(b.dataset.res), b.dataset.date, b.dataset.start, b.dataset.end, reload); return; }
    else if (act === 'join') {
      await api('waitlist/join', { resourceId: b.dataset.rid, date: b.dataset.date, start: b.dataset.start, end: b.dataset.end });
      toast('Added to the waitlist'); closeModal();
    }
    reload();
  }));
}

function openBooking(res, date, start, end, reload) {
  const form = modal('Reserve ' + res.name, `
    <p class="muted small" style="margin-top:-6px">${esc(res.building)} - ${esc(res.typeLabel)}, up to ${res.capacity}. Open ${res.open}:00 to ${res.close}:00.</p>
    <div class="field"><label>Date</label><input type="date" name="date" value="${date || addDays(todayStr(), 1)}" min="${todayStr()}" required></div>
    <div class="cols"><div class="field"><label>Start</label><input type="time" name="start" value="${start || '10:00'}" required></div>
    <div class="field"><label>End</label><input type="time" name="end" value="${end || '11:00'}" required></div></div>
    <div class="field"><label>Purpose</label><input name="purpose" placeholder="What is this for?"></div>
    <div class="field"><label>Attendees</label><input type="number" name="attendees" min="1" max="${res.capacity}" value="1"></div>
    <div class="warn-line">${esc(res.approval)}.</div><div id="conflict"></div>`,
    async v => {
      try {
        const r = await api('reserve', { resourceId: res.id, ...v });
        closeModal();
        toast(r.status === 'CONFIRMED' ? 'Reservation confirmed' : 'Request submitted for approval');
        reload();
      } catch (e) {
        if (e.conflict) {
          $('#conflict').innerHTML = `<div class="note" style="margin-top:10px">${esc(e.message)}. Join the waitlist to be notified if it opens up.
            <div style="margin-top:8px"><button type="button" class="btn sm primary" data-act="join" data-rid="${res.id}" data-date="${v.date}" data-start="${v.start}" data-end="${v.end}">Join waitlist</button></div></div>`;
        } else throw e;
      }
    }, 'Reserve');
  bindActions(form, reload);
}

const VIEWS = {};

VIEWS.dashboard = async el => {
  const [mine, notes, wl, appr] = await Promise.all([api('reservations'), api('notifications'), api('waitlist'),
    (isAdmin() || state.me.safetyOfficer) ? api('approvals') : Promise.resolve([])]);
  const up = mine.filter(r => ['PENDING', 'CHANGE_PENDING', 'CONFIRMED', 'CHECKED_IN'].includes(r.status) && r.end >= state.now);
  el.innerHTML = `<div class="stats">
    <div class="stat"><span>Upcoming reservations</span><b>${up.length}</b></div>
    <div class="stat"><span>Awaiting approval</span><b>${mine.filter(r => r.status === 'PENDING' || r.status === 'CHANGE_PENDING').length}</b></div>
    <div class="stat"><span>On waitlists</span><b>${wl.length}</b></div>
    <div class="stat"><span>${isAdmin() || state.me.safetyOfficer ? 'Requests to review' : 'Booking limit'}</span><b>${isAdmin() || state.me.safetyOfficer ? appr.length : state.me.maxHours + ' h'}</b></div></div>
    <div class="two"><div class="card"><h2>Upcoming</h2>${table(['Resource', 'When', 'Status', ''], up.map(r => `<tr><td><b>${esc(r.resourceName)}</b><div class="small muted">${esc(r.purpose)}</div></td>
      <td>${when(r.start, r.end)}</td><td>${statusText(r)}</td><td>${resActions(r, state.now)}</td></tr>`), 'No upcoming reservations. Find a resource to get started.')}</div>
    <div class="card"><h2>Notifications</h2>${notes.length ? notes.slice(0, 8).map(n => `<div class="notif ${n.read ? '' : 'unread'}">${esc(n.message)}<small>${niceDate(n.time)}, ${timeOf(n.time)}</small></div>`).join('') : '<div class="empty">No notifications.</div>'}
    ${notes.some(n => !n.read) ? '<button class="btn sm" id="markread" style="margin-top:10px">Mark all as read</button>' : ''}</div></div>`;
  if ($('#markread')) $('#markread').onclick = guard(async () => { await api('notifications/read'); route(); });
  bindActions(el, route);
};

VIEWS.resources = async el => {
  const f = VIEWS.resources.filters || (VIEWS.resources.filters = { date: addDays(todayStr(), 1) });
  el.innerHTML = `<div class="card"><form class="filters" id="flt">
    <div><label>Search</label><input name="q" value="${esc(f.q || '')}" placeholder="Name, building, owner"></div>
    <div><label>Type</label><select name="type"><option value="">All types</option>${['ROOM:Study room', 'LAB:Laboratory', 'MEETING:Meeting space', 'EQUIPMENT:Equipment'].map(t => { const [v, l] = t.split(':'); return `<option value="${v}" ${f.type === v ? 'selected' : ''}>${l}</option>`; }).join('')}</select></div>
    <div><label>Min. capacity</label><input type="number" name="minCapacity" min="1" value="${esc(f.minCapacity || '')}"></div>
    <div><label>Feature</label><input name="feature" value="${esc(f.feature || '')}" placeholder="Projector, whiteboard"></div>
    <div><label>Date</label><input type="date" name="date" value="${esc(f.date || '')}"></div>
    <div><label>From</label><input type="time" name="start" value="${esc(f.start || '')}"></div>
    <div><label>To</label><input type="time" name="end" value="${esc(f.end || '')}"></div>
    <label class="check"><input type="checkbox" name="accessible" value="true" ${f.accessible ? 'checked' : ''}> Wheelchair accessible</label>
    <label class="check"><input type="checkbox" name="mine" value="true" ${f.mine ? 'checked' : ''}> Only what I can book</label>
    <div><button class="btn primary">Search</button></div></form></div><div id="results"></div>`;
  const run = guard(async () => {
    const p = {}; for (const [k, v] of new FormData($('#flt'))) if (v) p[k] = v;
    Object.assign(f, { q: '', type: '', minCapacity: '', feature: '', start: '', end: '', accessible: false, mine: false }, p);
    const list = await api('resources', p);
    const timed = p.start && p.end;
    $('#results').innerHTML = list.length ? `<div class="res-grid">${list.map(r => `<div class="res">
      <div class="res-top"><div><h3>${esc(r.name)}</h3><div class="meta">${esc(r.building)} - ${esc(r.owner)}</div></div><span class="type ${r.type}">${esc(r.typeLabel)}</span></div>
      <div class="facts"><div><span>Capacity</span>${r.capacity}</div><div><span>Open</span>${r.open}:00 - ${r.close}:00</div>
        <div><span>Check-in</span>${r.checkInOpens} min before</div><div><span>No-show after</span>${r.noShowGrace} min</div></div>
      <div class="tags">${r.features.map(x => `<span class="tag">${esc(x)}</span>`).join('')}${r.accessible ? '<span class="tag">Accessible</span>' : ''}</div>
      <div class="tags">${r.roleLabels.map(x => `<span class="tag role">${esc(x)}</span>`).join('')}</div>
      <div class="small muted">${esc(r.approval)}${r.calendarSync ? '' : ' - not added to calendars'}</div>
      ${r.training ? `<div class="small ${r.accessProblem ? 'warn-line' : 'muted'}">Requires training: ${esc(r.training)}</div>` : ''}
      ${r.maintenance.length ? `<div class="small warn-line">Maintenance: ${esc(niceDate(r.maintenance[0].start))}, ${esc(r.maintenance[0].reason)}</div>` : ''}
      <div class="foot">${timed ? `<span class="pill ${r.available ? 'free' : 'busy'}">${r.available ? 'Free' : 'Busy'}</span>` : '<span></span>'}
        <div class="row-actions">${r.accessProblem ? `<span class="small warn-line">${esc(r.accessProblem)}</span>` :
          `${timed && !r.available ? `<button class="btn sm" data-act="join" data-rid="${r.id}" data-date="${p.date}" data-start="${p.start}" data-end="${p.end}">Waitlist</button>` : ''}
           <button class="btn sm primary" data-act="book" data-date="${p.date || ''}" data-start="${p.start || ''}" data-end="${p.end || ''}" data-res='${esc(JSON.stringify(r))}'>Reserve</button>`}</div></div></div>`).join('')}</div>`
      : '<div class="card empty">No resources match these filters.</div>';
  });
  $('#flt').addEventListener('submit', e => { e.preventDefault(); run(); });
  bindActions($('#results'), run);
  run();
};

VIEWS.schedule = async el => {
  const day = VIEWS.schedule.day || (VIEWS.schedule.day = todayStr());
  const data = await api('schedule', { date: day });
  const from = Math.min(...data.rows.map(r => r.open)), to = Math.max(...data.rows.map(r => r.close)), span = to - from;
  const pos = iso => ((+iso.slice(11, 13) * 60 + +iso.slice(14, 16)) / 60 - from) / span * 100;
  const seg = (s, e) => { const a = Math.max(0, s.slice(0, 10) < day ? 0 : pos(s)), b = Math.min(100, e.slice(0, 10) > day ? 100 : pos(e)); return `left:${a}%;width:${Math.max(b - a, 1)}%`; };
  const hours = Array.from({ length: span + 1 }, (_, i) => `<span style="left:${i / span * 100}%">${pad(from + i)}</span>`).join('');
  const ext = data.external.map(x => `<div class="blk ext" style="${seg(x.start, x.end)}" title="${esc(x.title)}">${esc(x.title)}</div>`).join('');
  el.innerHTML = `<div class="card"><div style="display:flex;gap:10px;align-items:end;margin-bottom:14px;flex-wrap:wrap">
    <div><label>Date</label><input type="date" id="day" value="${day}"></div>
    <button class="btn" id="prev">Previous</button><button class="btn" id="next">Next</button>
    <div class="legend" style="margin-left:auto"><span><i style="background:var(--primary)"></i>Yours</span><span><i style="background:#dde4ed"></i>Reserved</span><span><i style="background:var(--warn-soft)"></i>Pending</span><span><i style="background:#e0e5ec"></i>Maintenance</span><span><i style="background:#fff;border-style:dashed"></i>Imported</span></div></div>
    <div class="scroll"><div style="min-width:760px">
    <div class="tl-head"><div></div><div class="tl-hours">${hours}</div></div>
    ${data.rows.map(r => `<div class="tl-row"><div class="tl-name"><a href="#/schedule" data-act="book" data-res='${esc(JSON.stringify(r))}' data-date="${day}" style="text-decoration:none;color:inherit"><b>${esc(r.name)}</b></a><small>${esc(r.building)}</small></div>
      <div class="tl-track" style="background-size:${100 / span}% 100%">
        <div style="position:absolute;top:0;bottom:0;left:0;width:${pos(day + 'T' + pad(r.open) + ':00')}%;background:#eef0f3"></div>
        <div style="position:absolute;top:0;bottom:0;right:0;width:${100 - pos(day + 'T' + pad(r.close) + ':00')}%;background:#eef0f3"></div>
        ${r.maintenance.filter(m => dateOf(m.start) <= day && dateOf(m.end) >= day).map(m => `<div class="blk maint" style="${seg(m.start, m.end)}">${esc(m.reason)}</div>`).join('')}
        ${r.bookings.map(b => `<div class="blk ${b.mine ? 'mine' : ''} ${b.status === 'PENDING' ? 'PENDING' : ''}" style="${seg(b.start, b.end)}" title="${esc(b.label)} ${timeOf(b.start)}-${timeOf(b.end)}">${esc(b.label)}</div>`).join('')}
        ${r.id === data.rows[0].id ? ext : ''}</div></div>`).join('')}
    </div></div></div>`;
  const go = d => { VIEWS.schedule.day = d; route(); };
  $('#day').onchange = e => go(e.target.value);
  $('#prev').onclick = () => go(addDays(day, -1));
  $('#next').onclick = () => go(addDays(day, 1));
  bindActions(el, route);
};

VIEWS.reservations = async el => {
  const all = isAdmin() && VIEWS.reservations.all;
  const list = await api('reservations', all ? { scope: 'all' } : {});
  el.innerHTML = `<div class="card">
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px"><h2 style="margin:0">${all ? 'All reservations' : 'My reservations'}</h2>
    <div class="row-actions">${isAdmin() ? `<button class="btn sm" id="scope">${all ? 'Show only mine' : 'Show everyone'}</button><button class="btn sm primary" id="sweep">Release no-shows</button>` : ''}</div></div>
    ${table(['Resource', all ? 'User' : 'Purpose', 'When', 'Status', ''], list.map(r => `<tr><td><b>${esc(r.resourceName)}</b><div class="small muted">${esc(r.building)}</div></td>
      <td>${esc(all ? r.userName : r.purpose)}</td><td>${when(r.start, r.end)}</td><td>${statusText(r)}</td><td>${resActions(r, state.now)}</td></tr>`))}</div>`;
  if ($('#scope')) $('#scope').onclick = () => { VIEWS.reservations.all = !all; route(); };
  if ($('#sweep')) $('#sweep').onclick = guard(async () => { const r = await api('sweep'); toast(r.released + ' unused reservation(s) released'); route(); });
  bindActions(el, route);
};

VIEWS.manage = async el => {
  const m = VIEWS.manage.s || (VIEWS.manage.s = { tab: 'review', resource: '', date: '' });
  const all = await api('reservations', { scope: 'all' });
  if (!m.date) {
    const days = all.filter(r => r.status === 'CHECKED_IN').map(r => dateOf(r.start)).sort();
    m.date = days.includes(todayStr()) ? todayStr() : (days.pop() || todayStr());
  }
  const nowMs = new Date(state.now).getTime();
  const overdue = all.filter(r => (r.status === 'CONFIRMED' || r.status === 'CHANGE_PENDING') && new Date(r.start).getTime() + r.noShowGrace * 60000 < nowMs).length;
  const resources = [...new Map(all.map(r => [r.resourceId, r.resourceName])).entries()].sort((a, b) => a[1].localeCompare(b[1]));
  const groups = [['review', 'Awaiting approval', ['PENDING', 'CHANGE_PENDING']], ['CONFIRMED', 'Confirmed', ['CONFIRMED']], ['CHECKED_IN', 'Checked in', ['CHECKED_IN']],
    ['REJECTED', 'Rejected', ['REJECTED']], ['CANCELLED', 'Cancelled', ['CANCELLED']], ['NO_SHOW', 'No-show', ['NO_SHOW']], ['all', 'All', null]];
  const inScope = r => !m.resource || r.resourceId === m.resource;
  const count = g => all.filter(r => inScope(r) && (!g[2] || g[2].includes(r.status))).length;
  const tabs = groups.map(g => `<button class="btn sm ${m.tab === g[0] ? 'primary' : ''}" data-tab="${g[0]}">${g[1]} (${count(g)})</button>`).join('')
    + `<button class="btn sm ${m.tab === 'attendance' ? 'primary' : ''}" data-tab="attendance">Attendance</button>`;
  const resSelect = `<div style="min-width:200px"><label>Place</label><select id="mres"><option value="">All places</option>${resources.map(x => `<option value="${x[0]}" ${m.resource === x[0] ? 'selected' : ''}>${esc(x[1])}</option>`).join('')}</select></div>`;
  let body = '';
  if (m.tab === 'attendance') {
    const present = all.filter(r => inScope(r) && r.status === 'CHECKED_IN' && dateOf(r.start) === m.date);
    const missed = all.filter(r => inScope(r) && r.status === 'NO_SHOW' && dateOf(r.start) === m.date).length;
    const byRes = new Map();
    present.forEach(r => { if (!byRes.has(r.resourceName)) byRes.set(r.resourceName, []); byRes.get(r.resourceName).push(r); });
    const people = present.reduce((n, r) => n + r.attendees, 0);
    body = `<div class="stats" style="margin-top:16px"><div class="stat"><span>Checked-in bookings</span><b>${present.length}</b></div><div class="stat"><span>People present</span><b>${people}</b></div><div class="stat"><span>No-shows</span><b>${missed}</b></div><div class="stat"><span>Places in use</span><b>${byRes.size}</b></div></div>`
      + (present.length ? [...byRes.entries()].map(([name, rows]) => `<div class="card"><div class="card-head"><h2>${esc(name)}</h2><span class="muted">${rows.length} booking(s), ${rows.reduce((n, r) => n + r.attendees, 0)} people</span></div>
        ${table(['Booked by', 'Purpose', 'Time', 'People', 'Checked in at', ''], rows.map(r => `<tr><td><b>${esc(r.userName)}</b><div class="small muted">${esc(r.userRole)}</div></td><td>${esc(r.purpose)}</td><td>${timeOf(r.start)} - ${timeOf(r.end)}</td><td>${r.attendees}</td><td>${r.checkedInAt ? timeOf(r.checkedInAt) : ''}</td>
          <td><div class="row-actions"><button class="btn sm" data-act="modify" data-id="${r.id}">Change time</button><button class="btn sm danger" data-act="cancel" data-id="${r.id}">Cancel</button></div></td></tr>`))}</div>`).join('') : '<div class="card empty">Nobody has checked in for this date.</div>');
  } else {
    const g = groups.find(x => x[0] === m.tab);
    const rows = all.filter(r => inScope(r) && (!g[2] || g[2].includes(r.status)));
    body = `<div class="card" style="margin-top:16px">${table(['Place', 'Booked by', 'When', 'People', 'Status', ''], rows.map(r => `<tr><td><b>${esc(r.resourceName)}</b><div class="small muted">${esc(r.purpose)}</div></td>
      <td>${esc(r.userName)}<div class="small muted">${esc(r.userRole)}</div></td><td>${when(r.start, r.end)}</td><td>${r.attendees}</td><td>${statusText(r)}</td>
      <td><div class="row-actions">${r.status === 'PENDING' || r.status === 'CHANGE_PENDING' ? `<button class="btn sm primary" data-act="approve" data-id="${r.id}">Approve</button><button class="btn sm" data-act="reject" data-id="${r.id}">Reject</button>` : ''}${resActions(r, state.now)}</div></td></tr>`), 'No bookings in this group.')}</div>`;
  }
  el.innerHTML = `${overdue ? `<div class="note" style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap"><span>${overdue} confirmed booking(s) passed their start time without a check-in.</span><button class="btn sm primary" id="sweep">Release no-shows</button></div>` : ''}<div class="card"><div style="display:flex;gap:12px;align-items:end;flex-wrap:wrap">${resSelect}
    ${m.tab === 'attendance' ? `<div><label>Date</label><input type="date" id="mdate" value="${m.date}"></div>` : ''}
    <div class="row-actions" style="margin-left:auto">${tabs}</div></div></div>${body}`;
  el.querySelectorAll('[data-tab]').forEach(b => b.onclick = () => { m.tab = b.dataset.tab; route(); });
  $('#mres').onchange = e => { m.resource = e.target.value; route(); };
  if ($('#sweep')) $('#sweep').onclick = guard(async () => { const r = await api('sweep'); toast(r.released + ' unused reservation(s) released'); route(); });
  if ($('#mdate')) $('#mdate').onchange = e => { m.date = e.target.value; route(); };
  bindActions(el, route);
};

VIEWS.approvals = async el => {
  const list = await api('approvals');
  el.innerHTML = `<div class="card">${table(['Resource', 'Requested by', 'When', 'Step', ''], list.map(r => `<tr><td><b>${esc(r.resourceName)}</b><div class="small muted">${esc(r.purpose)}</div></td>
      <td>${esc(r.userName)}</td><td>${when(r.start, r.end)}${r.changeStart ? `<div class="small muted">Change to: ${when(r.changeStart, r.changeEnd)}</div>` : ''}</td><td>${r.status === 'CHANGE_PENDING' ? 'Time change' : r.waitingFor === 'SAFETY' ? 'Safety review' : 'Admin approval'}<div class="small muted">Remaining: ${r.steps.join(' then ')}</div></td>
      <td><div class="row-actions"><button class="btn sm primary" data-act="approve" data-id="${r.id}">Approve</button><button class="btn sm danger" data-act="reject" data-id="${r.id}">Reject</button></div></td></tr>`), 'No requests are waiting for you.')}</div>`;
  bindActions(el, route);
};

VIEWS.waitlist = async el => {
  const list = await api('waitlist');
  el.innerHTML = `<div class="card">${table(['Resource', isAdmin() ? 'User' : 'Joined', 'Requested slot', 'Status', ''], list.map(w => `<tr><td><b>${esc(w.resourceName)}</b></td>
      <td>${isAdmin() ? esc(w.userName) : niceDate(w.joinedAt) + ', ' + timeOf(w.joinedAt)}</td><td>${when(w.start, w.end)}</td>
      <td>${w.notified ? `<span class="pill free">Held for you until ${timeOf(w.holdUntil)}</span>` : '<span class="pill">Waiting</span>'}</td>
      <td><div class="row-actions">${w.notified ? `<button class="btn sm primary" data-act="book" data-date="${dateOf(w.start)}" data-start="${timeOf(w.start)}" data-end="${timeOf(w.end)}" data-res='${esc(JSON.stringify({ id: w.resourceId, name: w.resourceName, building: '', typeLabel: 'Resource', capacity: 99, open: 8, close: 22, approval: 'Your request follows the resource policy' }))}'>Reserve</button>` : ''}
      <button class="btn sm" data-act="leave" data-id="${w.id}">Leave</button></div></td></tr>`), 'You are not on any waitlist. Open a busy resource and choose Waitlist.')}</div>`;
  bindActions(el, route);
};

const SAMPLE_ICS = d => `BEGIN:VCALENDAR\nVERSION:2.0\nBEGIN:VEVENT\nDTSTART:${d.replace(/-/g, '')}T130000\nDTEND:${d.replace(/-/g, '')}T143000\nSUMMARY:Linear Algebra Tutorial\nEND:VEVENT\nBEGIN:VEVENT\nDTSTART:${d.replace(/-/g, '')}T160000\nDTEND:${d.replace(/-/g, '')}T170000\nSUMMARY:Advisor meeting\nEND:VEVENT\nEND:VCALENDAR`;

VIEWS.calendar = async el => {
  const events = await api('calendar/events');
  el.innerHTML = `<div class="two"><div class="card"><h2>Export</h2><p class="muted">Your active reservations as an ICS file.</p>
    <button class="btn primary" id="export">Download .ics</button></div>
    <div class="card"><h2>Import events</h2><p class="muted">Paste ICS text from an external calendar.</p>
    <textarea id="ics" rows="9" style="font-family:Consolas,monospace;font-size:12px">${esc(SAMPLE_ICS(addDays(todayStr(), 1)))}</textarea>
    <div style="margin-top:10px"><button class="btn primary" id="import">Import events</button></div></div></div>
    <div class="card"><h2>Imported events</h2>${table(['Title', 'When'], events.map(e => `<tr><td>${esc(e.title)}</td><td>${when(e.start, e.end)}</td></tr>`), 'No imported events.')}</div>`;
  $('#export').onclick = guard(async () => {
    const text = await api('calendar/export');
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([text], { type: 'text/calendar' }));
    a.download = 'my-reservations.ics'; a.click();
  });
  $('#import').onclick = guard(async () => { const r = await api('calendar/import', { ics: $('#ics').value }); toast(r.imported + ' event(s) imported'); route(); });
};

VIEWS.reports = async el => {
  const r = await api('reports');
  const rep = x => `<div class="card"><h2>${esc(x.title)}</h2><p class="muted" style="margin-top:-4px">${esc(x.summary)}</p>
    ${table(x.columns, x.rows.map(row => `<tr>${row.map(c => `<td>${esc(c)}</td>`).join('')}</tr>`))}</div>`;
  el.innerHTML = rep(r.utilization) + rep(r.cancellations);
};

VIEWS.catalog = async el => {
  const [tree, list] = await Promise.all([api('tree'), api('resources')]);
  const node = n => n.leaf ? `<li>${esc(n.name)} <span class="muted small">- ${esc(n.kind)}, ${n.capacity}</span></li>`
    : `<li><b>${esc(n.name)}</b> <span class="muted small">${n.kind === 'CAMPUS' ? '' : 'total capacity ' + n.capacity}</span><ul>${n.children.map(node).join('')}</ul></li>`;
  el.innerHTML = `<div class="two"><div class="card tree"><h2>Hierarchy</h2><ul>${node(tree)}</ul></div>
    <div class="card"><h2>Buildings</h2>${table(['Name', 'Resources', 'Capacity', ''], tree.children.map(b => `<tr><td><b>${esc(b.name)}</b></td><td>${b.children.length}</td><td>${b.capacity}</td><td><button class="btn sm" data-rename="${b.id}" data-bname="${esc(b.name)}">Rename</button></td></tr>`), 'No buildings yet.')}
      <div class="row-actions" style="margin-top:14px"><button class="btn primary" id="addres">Add resource</button><button class="btn" id="addb">Add building</button></div></div></div>
    <div class="card"><h2>Resources</h2>${table(['Name', 'Building', 'Type', 'Capacity', 'Hours', 'Who can book', ''], list.map(r => `<tr><td><b>${esc(r.name)}</b><div class="small muted">${esc(r.features.join(', '))}</div></td>
      <td>${esc(r.building)}</td><td>${esc(r.typeLabel)}</td><td>${r.capacity}</td><td>${r.open}:00 - ${r.close}:00</td><td class="small">${esc(r.roleLabels.join(', '))}</td>
      <td><div class="row-actions"><button class="btn sm" data-edit='${esc(JSON.stringify(r))}'>Edit</button><button class="btn sm" data-maint="${r.id}" data-name="${esc(r.name)}">Maintenance</button></div></td></tr>`))}</div>`;
  const resForm = (r, buildings) => `${!r ? `<div class="field"><label>Building</label><select name="buildingId">${buildings.map(b => `<option value="${b.id}">${esc(b.name)}</option>`).join('')}</select></div>
      <div class="field"><label>Type</label><select name="type"><option value="ROOM">Study room</option><option value="LAB">Laboratory</option><option value="MEETING">Meeting space</option><option value="EQUIPMENT">Equipment</option></select></div>` : ''}
    <div class="field"><label>Name</label><input name="name" value="${esc(r?.name || '')}" required></div>
    <div class="cols"><div class="field"><label>Capacity</label><input type="number" name="capacity" min="1" value="${r?.capacity || 4}" required></div>
    <div class="field"><label>Owner</label><input name="owner" value="${esc(r?.owner || '')}"></div></div>
    <div class="cols"><div class="field"><label>Opens (hour)</label><input type="number" name="open" min="0" max="22" value="${r?.open ?? 8}"></div>
    <div class="field"><label>Closes (hour)</label><input type="number" name="close" min="1" max="23" value="${r?.close ?? 20}"></div></div>
    <div class="field"><label>Features (comma separated)</label><input name="features" value="${esc(r?.features.join(', ') || '')}"></div>
    <div class="cols"><div class="field"><label>Required training</label><input name="training" value="${esc(r?.training || '')}" placeholder="None"></div>
    <div class="field"><label>Approval policy</label><select name="approval">${[['', 'Type default'], ['IMMEDIATE', 'Instant confirmation'], ['ADMIN', 'Admin approval (students, TAs)'], ['SAFETY', 'Safety review']].map(([k, l]) => `<option value="${k}" ${r && r.approvalKey === k ? 'selected' : ''}>${l}</option>`).join('')}</select></div></div>
    <div class="cols"><div class="field"><label>Check-in opens (min before)</label><input type="number" name="checkInOpens" min="0" max="120" value="${r?.checkInOpens ?? ''}" placeholder="Type default"></div>
    <div class="field"><label>No-show after (min)</label><input type="number" name="noShowGrace" min="5" max="120" value="${r?.noShowGrace ?? ''}" placeholder="Type default"></div></div>
    <label class="check"><input type="checkbox" name="calendarSync" ${r ? (r.calendarSync ? 'checked' : '') : 'checked'}> Add reservations to calendars</label>
    <label class="check"><input type="checkbox" name="accessible" value="true" ${r?.accessible !== false ? 'checked' : ''}> Wheelchair accessible</label>
    <div class="field"><label>Who can book (leave all unchecked for the type default)</label><div class="checks">${ROLES.map(([k, l]) => `<label class="check"><input type="checkbox" data-role="${k}" ${r?.roles.includes(k) ? 'checked' : ''}> ${l}</label>`).join('')}</div></div>`;
  const buildings = tree.children;
  const rolesOf = form => [...form.querySelectorAll('[data-role]:checked')].map(x => x.dataset.role).join(',');
  $('#addres').onclick = () => modal('Add resource', resForm(null, buildings), async (v, form) => { await api('admin/resource', { ...v, roles: rolesOf(form), calendarSync: form.calendarSync.checked ? 'true' : 'false' }); closeModal(); toast('Resource added'); route(); });
  $('#addb').onclick = () => modal('Add building', '<div class="field"><label>Name</label><input name="name" required></div>', async v => { await api('admin/building', v); closeModal(); toast('Building added'); route(); });
  el.addEventListener('click', e => {
    const ed = e.target.closest('[data-edit]'), mt = e.target.closest('[data-maint]'), rn = e.target.closest('[data-rename]');
    if (rn) modal('Rename building', `<div class="field"><label>Name</label><input name="name" value="${esc(rn.dataset.bname)}" required></div>`, async v => { await api('admin/building/rename', { id: rn.dataset.rename, name: v.name }); closeModal(); toast('Building renamed'); route(); });
    if (ed) { const r = JSON.parse(ed.dataset.edit); modal('Edit ' + r.name, resForm(r, buildings), async (v, form) => { await api('admin/resource', { ...v, id: r.id, roles: rolesOf(form), calendarSync: form.calendarSync.checked ? 'true' : 'false' }); closeModal(); toast('Resource updated'); route(); }); }
    if (mt) modal('Maintenance - ' + mt.dataset.name, `<div class="cols"><div class="field"><label>Start</label><input type="datetime-local" name="start" required></div>
      <div class="field"><label>End</label><input type="datetime-local" name="end" required></div></div><div class="field"><label>Reason</label><input name="reason" required></div>`,
      async v => { const r = await api('admin/maintenance', { ...v, resourceId: mt.dataset.maint }); closeModal(); toast(r.cancelled + ' reservation(s) cancelled'); route(); });
  });
};

const MATRIX = [
  ['Singleton', 'Creational', 'One shared catalog and booking store for the whole server.', 'CampusDataStore', 'Every request sees the same bookings.', 'Global state makes isolated testing harder (scenarios use fresh seed data).'],
  ['Factory Method', 'Creational', 'Each resource type starts with different policy, role access, training and check-in defaults.', 'ResourceFactory, RoomFactory, LabFactory, MeetingSpaceFactory, EquipmentFactory, Resource', 'Admin adds a Lab and it automatically needs safety review.', 'One creator class per type.'],
  ['Composite', 'Structural', 'Campus > building > room hierarchy handled uniformly.', 'ResourceComponent, Group, Resource', 'Total capacity of a building or a single room use the same call.', 'Generic interface hides leaf-only fields.'],
  ['Proxy', 'Structural', 'Role access, training, hours, advance-booking window and maintenance checks before booking.', 'BookingService, RealBookingService, EligibilityProxy', 'A student is refused the Seminar Hall, and Omar the lab, before anything is stored.', 'Extra indirection on every booking.'],
  ['Strategy', 'Behavioral', 'Approval steps vary by resource and requester.', 'ApprovalStrategy, Immediate, AdminApproval, SafetyReview', 'Student lab request needs safety then admin; faculty only safety.', 'Clients must know which strategy a resource uses.'],
  ['Observer', 'Behavioral', 'Waiting users must learn when a slot opens.', 'SlotRelease.Subject, Observer, WaitlistObserver, ActivityLogObserver', 'Cancelling a booking notifies the first eligible person on the waitlist, who then holds the slot for 15 minutes.', 'Notification order is implicit.'],
  ['State', 'Behavioral', 'Allowed actions depend on the reservation lifecycle.', 'ReservationState, Pending, Confirmed, ChangePending, CheckedIn, Cancelled, Rejected, NoShow, Reservation', 'Cancelling a checked-in booking is refused; changing a confirmed booking moves it to ChangePending until an admin decides.', 'More classes than a status field.'],
  ['Builder (bonus)', 'Creational', 'Booking requests have several parts and need validation.', 'BookingRequestBuilder, BookingRequest', 'Attendees above room capacity are rejected at build().', 'Extra class for a small object.'],
  ['Adapter (bonus)', 'Structural', 'Mock external calendar uses ICS text.', 'CalendarProvider, IcsVendorCalendar, IcsAdapter', 'Export reservations and import external events.', 'Only a minimal ICS subset is supported.'],
  ['Facade (bonus)', 'Structural', 'Web layer needs one simple entry point.', 'CampusFacade', 'reserve() wires builder, proxy, booking and notifications.', 'Can grow into a large class.'],
  ['Chain of Responsibility (bonus)', 'Behavioral', 'Multi-step approvals with different approvers.', 'ApprovalHandler, SafetyReviewHandler, AdminHandler', 'Safety officer approves step one, admin step two.', 'A request with no handler fails at runtime.'],
  ['Template Method (bonus)', 'Behavioral', 'Reports share one skeleton.', 'ReportTemplate, UtilizationReport, CancellationReport', 'Utilization and cancellation reports differ only in row collection.', 'Inheritance couples reports to the template.']
];

const UML = [['uml-00-complete', 'Complete class diagram'], ['uml-01-domain-model', 'Domain model'], ['uml-02-singleton', 'Singleton'], ['uml-03-factory-method', 'Factory Method'], ['uml-04-composite', 'Composite'], ['uml-05-proxy', 'Proxy'], ['uml-06-strategy', 'Strategy'], ['uml-07-observer', 'Observer'], ['uml-08-state', 'State'], ['uml-09-builder', 'Builder (bonus)'], ['uml-10-adapter', 'Adapter (bonus)'], ['uml-11-facade', 'Facade (bonus)'], ['uml-12-chain-of-responsibility', 'Chain of Responsibility (bonus)'], ['uml-13-template-method', 'Template Method (bonus)']];

VIEWS.patterns = async el => {
  const scen = await api('patterns');
  el.innerHTML = `<div class="card"><h2>Pattern matrix</h2><div class="scroll"><table class="matrix"><thead><tr><th>Pattern</th><th>Design problem</th><th>Participating classes</th><th>Usage scenario</th><th>Benefit / trade-off</th></tr></thead><tbody>
    ${MATRIX.map(m => `<tr><td>${m[0]}<div class="small muted" style="font-weight:400">${m[1]}</div></td><td>${m[2]}</td><td class="small">${m[3]}</td><td>${m[4]}</td><td>${m[5]}</td></tr>`).join('')}</tbody></table></div></div>
    <div class="card"><h2>UML class diagrams</h2><div class="res-grid">${UML.map(u => `<a href="uml/${u[0]}.png" target="_blank" class="res" style="text-decoration:none;color:inherit"><b>${u[1]}</b><img src="uml/${u[0]}.png" alt="${u[1]}" style="width:100%;border:1px solid var(--line);border-radius:6px;background:#fff"></a>`).join('')}</div></div>
    <div class="card"><h2>Live scenarios</h2>${scen.map(s => `<details style="margin-bottom:8px"><summary>${s.pattern} <span class="muted small">${s.category}${s.bonus ? ', bonus' : ''}</span></summary><pre class="out">${esc(s.output.join('\n'))}</pre></details>`).join('')}</div>`;
};

boot();
