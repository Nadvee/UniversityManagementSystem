import { Component } from '../core/Component.js';
import { DashboardSearch } from './DashboardSearch.js';
import { DashboardTasks } from './DashboardTasks.js';

export class DashboardView extends Component {
    #search;
    #tasks;
    #firstRender = true;

    constructor(kit) {
        super(kit);
        this.#search = new DashboardSearch(kit);
        this.#tasks = new DashboardTasks(kit);
    }

    render(content, main, rail, data, notices) {
        this.#search.update(data, notices);
        const focused = document.activeElement;
        const focusId = focused?.id && content.contains(focused) ? focused.id : '';
        content.innerHTML = '<div class="dashboard-layout' + (this.#firstRender ? ' dashboard-entering' : '') + '"><div class="dashboard-primary">' + main +
            '</div><aside class="dashboard-rail" aria-label="Tasks and updates">' + this.#tasks.render(data.tasks || []) + rail + '</aside></div>';
        this.#firstRender = false;
        if (focusId) document.getElementById(focusId)?.focus({ preventScroll: true });
    }

    bind(api, refresh) {
        this.#tasks.bind(api, refresh);
        this.dependencies.actions(action => { if (action === 'dashboard-search') this.#search.open(); });
    }

    welcome({ user, semester, href, action, label, value, progress, metricHref = href, detail }) {
        const { esc } = this.dependencies;
        const firstName = user.full_name.trim().split(/\s+/)[0];
        const role = user.role.charAt(0) + user.role.slice(1).toLowerCase();
        const ring = Number.isFinite(progress);
        const fill = ring ? Math.max(0, Math.min(100, progress)) : 0;
        return '<section class="dashboard-welcome"><div class="dashboard-welcome-copy">' +
            '<span class="dashboard-workspace-label">' + esc(role) + ' workspace</span>' +
            '<h2>Hello, ' + esc(firstName) + '.</h2><p>' + esc(semester || 'Current semester') + '</p>' +
            '<a class="dashboard-welcome-link" href="' + esc(href) + '">' + esc(action) +
            '<span aria-hidden="true">→</span></a></div>' +
            '<div class="dashboard-insight-wrap"><a class="dashboard-hero-insight' + (ring ? ' has-ring' : '') +
            '" href="' + esc(metricHref) + '" aria-describedby="dashboard-metric-detail" style="--dashboard-progress:' + fill + '%">' +
            '<span><strong>' + esc(value) + '</strong><small>' + esc(label) + '</small></span></a>' +
            '<span class="dashboard-metric-tip" role="tooltip" id="dashboard-metric-detail">' + esc(detail) + '</span></div></section>';
    }

    dates(data, windowHref) {
        const { esc, panel, body } = this.dependencies;
        const today = new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Dhaka' }).format();
        const events = (data.tasks || []).filter(task => !task.completed && task.due_date).map(task => ({
            when: task.due_date + 'T23:59:59', title: task.title, kind: task.due_date < today ? 'Overdue task' : 'Task due', task: task.id
        }));
        for (const window of data.windows || []) {
            if (!['OPEN', 'SCHEDULED'].includes(window.status)) continue;
            const open = window.status === 'OPEN';
            const when = open ? window.end_at : window.start_at;
            if (when && when.slice(0, 10) >= today) events.push({
                when, title: window.name, kind: (open ? 'Advising closes' : 'Advising opens') + ' · ' + when.slice(11, 16), href: windowHref
            });
        }
        events.sort((a, b) => a.when.localeCompare(b.when));
        const month = new Intl.DateTimeFormat('en-GB', { month: 'short', timeZone: 'UTC' });
        const rows = events.map(event => {
            const date = event.when.slice(0, 10);
            const tag = event.href ? '<a href="' + esc(event.href) + '"' : '<button type="button" data-action="task-edit" data-id="' + esc(event.task) + '"';
            return '<li>' + tag + ' class="dashboard-date-row"><time datetime="' + esc(date) + '" title="' + esc(date) + '">' +
                '<small>' + esc(month.format(new Date(date + 'T12:00:00Z'))) + '</small><b>' + esc(date.slice(8)) + '</b></time><span>' +
                '<strong>' + esc(event.title) + '</strong><small>' + esc(event.kind) + '</small></span><i aria-hidden="true">→</i>' +
                (event.href ? '</a>' : '</button>') + '</li>';
        }).join('');
        return panel('Dates & deadlines', body(rows ? '<ul class="dashboard-dates">' + rows + '</ul>' :
            '<p class="dashboard-empty">No upcoming dates.</p>'));
    }

    stats(cards) {
        const { esc } = this.dependencies;
        return '<div class="dashboard-stats">' + cards.map(({ label, value, hint, href, icon }) =>
            '<a class="dashboard-stat" href="' + esc(href) + '"><span class="dashboard-stat-top">' +
                '<span class="dashboard-stat-icon" aria-hidden="true">' + esc(icon) + '</span>' +
                '<span class="dashboard-stat-arrow" aria-hidden="true">↗</span></span>' +
                '<strong class="dashboard-stat-value">' + esc(value) + '</strong><span class="dashboard-stat-label">' +
                esc(label) + '</span>' + (hint ? '<small>' + esc(hint) + '</small>' : '') + '</a>'
        ).join('') + '</div>';
    }

    activityChart(rows, selected) {
        if (!rows.length) return '';
        const { esc } = this.dependencies;
        const counts = new Map();
        for (const row of rows) counts.set(row.action, (counts.get(row.action) || 0) + 1);
        const segments = [...counts].map(([action, count]) => {
            const label = action.replaceAll('_', ' ') + ' · ' + count;
            return '<button type="button" data-activity="' + esc(action) + '" aria-label="' + esc(label) + '" title="' + esc(label) +
                '" aria-pressed="' + (selected === action) + '" style="flex-grow:' + count + '">' + count + '</button>';
        }).join('');
        return '<div class="dashboard-activity-chart" role="group" aria-label="Filter recent activity by type">' + segments + '</div>';
    }

    shortcuts(links) {
        const { esc, panel, body } = this.dependencies;
        return panel('Quick access', body('<div class="dashboard-shortcuts">' +
            links.map(([label, href, icon]) =>
                '<a href="' + esc(href) + '"><span class="dashboard-shortcut-icon" aria-hidden="true">' + esc(icon) +
                '</span><span>' + esc(label) + '</span><span class="dashboard-shortcut-arrow" aria-hidden="true">→</span></a>'
            ).join('') + '</div>'));
    }

    notices(notices) {
        const { $$, esc, fmtDate, panel, body } = this.dependencies;
        const expanded = new Set($$('.dashboard-notice[open]').map(node => node.dataset.noticeId));
        const rows = notices.map(notice => {
            const id = esc(notice.id);
            return '<details class="dashboard-notice" data-notice-id="' + id + '"' +
                (expanded.has(String(notice.id)) ? ' open' : '') + '>' +
                '<summary id="dashboard-notice-' + id + '"><span>' +
                (notice.category ? '<small>' + esc(notice.category) + '</small>' : '') +
                '<strong>' + esc(notice.title) + '</strong></span></summary>' +
                '<p>' + esc(notice.body) + '</p>' +
                (notice.start_at ? '<p>' + esc(fmtDate(notice.start_at)) + ' – ' + esc(fmtDate(notice.end_at)) + '</p>' : '') +
                (notice.published_at ? '<small>' + esc(fmtDate(notice.published_at)) + '</small>' : '') + '</details>';
        }).join('');
        return panel('Notice board', body(rows || '<p class="dashboard-empty">No notices at the moment.</p>'));
    }
}
