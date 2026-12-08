import { AdminPage } from '../../core/AdminPage.js';
import { DashboardView } from '../../components/DashboardView.js';

export class AdminDashboardPage extends AdminPage {
    constructor() { super('dashboard'); }

    async render() {
        const { content, ref, user } = this.context;
        const { $, $$, api, table, panel, body, badge, fmtDate, select } = this.ui.bindings(this.api);
        const view = new DashboardView(this.ui);
        let selectedAction = '';
        const activity = rows => {
            const filtered = selectedAction ? rows.filter(row => row.action === selectedAction) : rows;
            return table(filtered, [
                ['ID', 'id'], ['Action', row => badge(row.action)], ['By', 'actor'],
                ['Details', 'detail'], ['Time', row => fmtDate(row.created_at)]
            ], 'No activity to display.');
        };
        const load = this.watch(() => Promise.all([api('/dashboard/me'), api('/notices')]), ([data, notices]) => {
            const openWindows = data.windows.filter(window => window.status === 'OPEN');
            const welcome = view.welcome({
                user, semester: ref.semesters.find(semester => semester.is_current)?.name,
                href: '/admin/advising-control.html', action: 'Manage advising',
                label: 'Open windows', value: openWindows.length,
                detail: openWindows.length + ' open · ' + data.windows.filter(window => window.status === 'SCHEDULED').length + ' scheduled'
            });
            const stats = view.stats([
                { label: 'Students', value: data.students, hint: 'Student accounts',
                    href: '/admin/students.html', icon: '♧' },
                { label: 'Teachers', value: data.teachers, hint: 'Faculty accounts',
                    href: '/admin/teachers.html', icon: '♧' },
                { label: 'Sections', value: data.sections, hint: 'Course catalogue',
                    href: '/admin/offerings.html', icon: '▦' }
            ]);
            const actions = [...new Set(data.audit.map(row => row.action))].sort();
            if (selectedAction && !actions.includes(selectedAction)) selectedAction = '';
            const filter = select('Activity type', 'dashboard-action-filter', [
                ['', 'All activity'], ...actions.map(action => [action, action.replaceAll('_', ' ')])
            ], selectedAction);
            const recent = panel('Recent activity', body('<div class="dashboard-activity-filter">' + filter + view.activityChart(data.audit, selectedAction) + '</div>') +
                '<div id="dashboard-audit-rows">' + activity(data.audit) + '</div>', 'Latest 8 changes',
                '<a class="dashboard-panel-link" href="/admin/audit.html">Audit log <span aria-hidden="true">→</span></a>');

            const rail = view.shortcuts([
                    ['Teacher Requests', '/admin/teacher-requests.html', '☷'],
                    ['Permissions', '/admin/permissions.html', '⚿'],
                    ['Payments', '/admin/payments.html', '▣']
                ]) + view.notices(notices);
            view.render(content, welcome + stats + recent + view.dates(data, '/admin/advising-control.html'), rail, data, notices);
            const control = $('#dashboard-action-filter', content);
            control?.addEventListener?.('change', () => {
                selectedAction = control.value;
                $('#dashboard-audit-rows', content).innerHTML = activity(data.audit);
                for (const button of $$('[data-activity]', content)) button.setAttribute('aria-pressed', String(button.dataset.activity === selectedAction));
            });
            for (const button of $$('[data-activity]', content)) button.addEventListener('click', () => {
                control.value = selectedAction === button.dataset.activity ? '' : button.dataset.activity;
                control.dispatchEvent(new Event('change'));
            });
        });
        await load();
        view.bind(this.api, load);
    }
}
