import assert from 'node:assert/strict';
import fs from 'node:fs';
import { UiKit } from '../src/main/resources/static/js/core/UiKit.js';
import { ApplicationShell } from '../src/main/resources/static/js/components/ApplicationShell.js';
import { AdminDashboardPage } from '../src/main/resources/static/js/pages/admin/AdminDashboardPage.js';
import { TeacherDashboardPage } from '../src/main/resources/static/js/pages/teacher/TeacherDashboardPage.js';
import { StudentDashboardPage } from '../src/main/resources/static/js/pages/student/StudentDashboardPage.js';
import { AdvisingControlPage } from '../src/main/resources/static/js/pages/admin/AdvisingControlPage.js';

const pages = {
    TEACHER: ['dashboard', 'profile', 'course-selection', 'my-courses', 'attendance', 'grade-entry'],
    ADMIN: ['dashboard', 'teachers', 'students', 'teacher-requests', 'offerings', 'routine', 'advising-control', 'permissions', 'payments', 'audit', 'alumni-card'],
    STUDENT: ['dashboard', 'profile', 'rules', 'pre-advising', 'advising', 'routine', 'drop', 'grade-report', 'payment']
};
const allowed = new Set(['index.html', 'login.html', 'mock-gateway.html', 'student/payment-receipt.html']);
const app = { innerHTML: '' };
globalThis.document = { querySelector: () => app, querySelectorAll: () => [] };
const kit = new UiKit();
for (const [role, names] of Object.entries(pages)) {
    const area = role.toLowerCase();
    names.forEach(name => allowed.add(area + '/' + name + '.html'));
    const areaPages = names.map(name => name + '.html');
    if (role === 'STUDENT') areaPages.push('payment-receipt.html');
    assert.deepEqual(fs.readdirSync('src/main/resources/static/' + area).filter(name => name.endsWith('.html')).sort(), areaPages.sort());
    new ApplicationShell(kit).render({ role, full_name: 'Test User' }, 'dashboard');
    const nav = app.innerHTML.match(/<nav class="nav-items">([\s\S]*?)<\/nav>/)[1];
    assert.deepEqual([...nav.matchAll(/href="([^"]+)"/g)].map(match => match[1]), names.map(name => '/' + area + '/' + name + '.html'));
    assert.ok(app.innerHTML.includes('class="sidebar" id="workspace-sidebar" data-workspace="' + area + '"'));
    assert.match(nav, /aria-current="page"/);
}
kit.destroy();

for (const [role, Page] of [['ADMIN', AdminDashboardPage], ['TEACHER', TeacherDashboardPage], ['STUDENT', StudentDashboardPage]]) {
    const page = new Page(), nodes = new Map();
    const content = { innerHTML: '', addEventListener(event, listener) { this[event] = listener; } };
    const today = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone: 'Asia/Dhaka' }).format().toUpperCase();
    const chosenDay = today === 'MON' ? 'TUE' : 'MON';
    Object.assign(page.context, { content, user: { role, full_name: 'Test User', login_id: 'TEST1' }, ref: { semesters: [{ is_current: true, name: 'Current semester' }] } });
    const original = page.ui.bindings();
    page.ui.bindings = () => ({ ...original,
        actions() {},
        $(selector) {
            if (!nodes.has(selector)) nodes.set(selector, {
                innerHTML: '', dataset: {}, addEventListener(event, handler) { this[event] = handler; }
            });
            return nodes.get(selector);
        },
        $$(selector) { return selector === '.dashboard-notice[open]' ? [{ dataset: { noticeId: '42' } }] : []; },
        async api(path) {
            if (path === '/notices') return [
                { id: 43, title: 'Next session', body: 'Select courses next week.' },
                { id: 42, title: 'Room <update>', body: 'Rooms A & B are open.' }
            ];
            if (path === '/dashboard/me') return {
                students: 2, teachers: 1, sections: 3, windows: [],
                tasks: [{ id: 6, title: 'Review <draft>', completed: false, due_date: '2027-02-01' }],
                audit: [{ id: 1, action: 'CREATE_ACCOUNT', detail: 'Account created' },
                    { id: 2, action: 'CLOSE_WINDOW', detail: 'Window closed' }],
                assigned: 1, pending: 0, selectedCredit: 3,
                profile: { cgpa: 3.75, status: 'NEW', total_credits_completed: 0, department: 'CSE', semester: 'Current' },
                routine: [{ day: chosenDay, name: 'Computer Fundamentals', code: 'CSE101',
                    start_time: '09:00:00', end_time: '10:30:00', room: 'Room 1' }]
            };
            throw new Error('Unexpected request: ' + path);
        }
    });
    page.every = () => {};
    const watch = page.watch.bind(page);
    let refreshDashboard;
    page.watch = (...args) => (refreshDashboard = watch(...args));
    await page.render();
    assert.match(content.innerHTML, /class="dashboard-layout dashboard-entering"/);
    for (const match of content.innerHTML.matchAll(/href="([^"]+)"/g)) {
        const url = new URL(match[1], 'http://test/' + role.toLowerCase() + '/dashboard.html');
        assert.ok(allowed.has(url.pathname.slice(1)), 'Dashboard links to a removed page: ' + url.pathname);
    }
    assert.match(content.innerHTML, /Hello, Test\./);
    assert.match(content.innerHTML, /0 of 1 done/);
    assert.match(content.innerHTML, /Edit Review &lt;draft&gt;/);
    assert.match(content.innerHTML, /Dates &amp; deadlines/);
    assert.match(content.innerHTML, /data-notice-id="43">/);
    assert.match(content.innerHTML, /data-notice-id="42" open><summary/);
    assert.match(content.innerHTML, /Room &lt;update&gt;/);
    if (role === 'ADMIN') {
        const filter = nodes.get('#dashboard-action-filter');
        filter.value = 'CLOSE_WINDOW';
        filter.change();
        assert.match(nodes.get('#dashboard-audit-rows').innerHTML, /Window closed/);
        assert.doesNotMatch(nodes.get('#dashboard-audit-rows').innerHTML, /Account created/);
    } else {
        assert.match(content.innerHTML, /No classes scheduled for this day/);
        assert.match(content.innerHTML, /role="radiogroup" aria-label="Choose a day"/);
        assert.match(content.innerHTML, /1 class, 1.5 hours/);
        assert.match(content.innerHTML, /--class-fill:[\d.]+%;--hour-fill:100%/);
        assert.ok(content.innerHTML.includes('value="' + today + '" checked'));
        content.change({ target: { name: 'dashboard-day', value: chosenDay } });
        assert.match(nodes.get('#dashboard-day-classes').innerHTML, /Computer Fundamentals/);
        content.change({ target: { id: 'dashboard-measure', value: 'hours' } });
        assert.equal(nodes.get('.dashboard-week').dataset.measure, 'hours');
        assert.equal(nodes.get('.dashboard-week').innerHTML, '', 'Switching units must not replace the day controls.');
        await refreshDashboard();
        assert.ok(content.innerHTML.includes('data-measure="hours"'));
        assert.ok(content.innerHTML.includes('value="' + chosenDay + '" checked'));
        content.change({ target: { id: 'dashboard-measure', value: 'classes' } });
        assert.equal(nodes.get('.dashboard-week').dataset.measure, 'classes');
    }
    await refreshDashboard();
    assert.doesNotMatch(content.innerHTML, /dashboard-entering/);
    page.destroy();
}

const control = new AdvisingControlPage(), content = { innerHTML: '' }, forms = new Map(), nodes = new Map(), calls = [];
let action, dialog;
let windows = [{ id: 1, name: 'Advising session', start_at: '2026-11-24T09:00:00', end_at: '2026-11-24T11:00:00', duration_minutes: 120, status: 'OPEN' }];
Object.assign(control.context, { content, ref: { departments: [] } });
const original = control.ui.bindings();
control.ui.bindings = () => ({ ...original,
    $(selector) { if (!nodes.has(selector)) nodes.set(selector, { addEventListener() {} }); return nodes.get(selector); },
    actions(handler) { action = handler; },
    form(id, handler) { forms.set(id, handler); },
    modal() { dialog = { closed: false, close() { this.closed = true; } }; return dialog; },
    toast() {},
    async api(path, options = {}) {
        calls.push({ path, ...options });
        if (options.method === 'DELETE') { windows = []; return { message: 'Deleted' }; }
        return path === '/admin/windows' ? structuredClone(windows) : [];
    },
    async post(path) { calls.push({ path, method: 'POST' }); windows[0].status = path.endsWith('/close') ? 'CLOSED' : 'OPEN'; return { message: 'Updated' }; }
});
await control.render();
assert.match(content.innerHTML, /Create window/);
assert.match(content.innerHTML, /Open now/);
assert.match(content.innerHTML, /Close now/);
assert.doesNotMatch(content.innerHTML, /Cache|seat tools|Warm up|Reconcile|Check integrity/i);
await action('window-close', '1'); assert.equal(windows[0].status, 'CLOSED');
await action('window-open', '1'); assert.equal(windows[0].status, 'OPEN');
await action('window-delete', '1'); assert.equal(windows.length, 1);
await forms.get('#delete-window-form')(); assert.equal(windows.length, 0); assert.equal(dialog.closed, true);
assert.ok(calls.every(call => !/cache|seat/.test(call.path)));
control.destroy();
console.log('Workspace checks passed: 27 role pages, mock checkout, correct menus and dashboard links, and advising controls.');
