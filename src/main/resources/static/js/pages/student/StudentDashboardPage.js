import { StudentPage } from '../../core/StudentPage.js';
import { DashboardView } from '../../components/DashboardView.js';
import { DashboardSchedule } from '../../components/DashboardSchedule.js';
import { WindowBanner } from '../../components/WindowBanner.js';
import { CountdownTimer } from '../../components/CountdownTimer.js';

export class StudentDashboardPage extends StudentPage {
    constructor() { super('dashboard'); }

    async render() {
        const { content, ref, user } = this.context;
        const { api, esc, panel, body } = this.ui.bindings(this.api);
        const view = new DashboardView(this.ui);
        const schedule = new DashboardSchedule(this.ui, content, {
            title: 'Weekly class schedule', href: '/student/routine.html'
        });
        const windowBanner = new WindowBanner(this.ui);
        const timer = new CountdownTimer(this.ui);
        const load = this.watch(() => Promise.all([api('/dashboard/me'), api('/notices')]), ([data, notices]) => {
            const { profile, routine } = data;
            const cgpa = profile.cgpa == null ? '—' : Number(profile.cgpa).toFixed(2);
            const welcome = view.welcome({
                user, semester: ref.semesters.find(semester => semester.is_current)?.name,
                href: '/student/grade-report.html', action: 'View grade report',
                label: 'Current CGPA', value: cgpa, progress: profile.cgpa == null ? undefined : Number(profile.cgpa) * 25,
                detail: profile.cgpa == null ? 'No published GPA yet' : cgpa + ' out of 4.00 · ' + profile.total_credits_completed + ' credits completed'
            });
            const stats = view.stats([
                { label: 'Credits completed', value: profile.total_credits_completed, hint: 'Academic record',
                    href: '/student/grade-report.html', icon: '✓' },
                { label: 'Weekly classes', value: routine.length, hint: 'Confirmed course sessions',
                    href: '/student/routine.html', icon: '▦' },
                { label: 'Selected credits', value: data.selectedCredit ?? 0, hint: 'Confirmed courses and holds',
                    href: '/student/advising.html', icon: '▤' }
            ]);
            const profileRows = [['Student ID', user.login_id], ['Department', profile.department],
                ['Academic standing', profile.status]].map(([label, value]) =>
                '<div><dt>' + esc(label) + '</dt><dd>' + esc(value) + '</dd></div>').join('');
            const rail = panel('Advising window', '<div class="dashboard-window-banner">' + windowBanner.render(data.windows) + '</div>') +
                panel('Student profile', body('<dl class="dashboard-profile">' + profileRows + '</dl>'), '',
                    '<a class="dashboard-panel-link" href="/student/profile.html">Profile <span aria-hidden="true">→</span></a>') +
                view.notices(notices) + view.shortcuts([
                    ['Pre-Advising', '/student/pre-advising.html', '▤'],
                    ['Semester Drop', '/student/drop.html', '⊖'],
                    ['Payment', '/student/payment.html', '▣']
                ]);
            view.render(content, welcome + stats + schedule.render(routine) + view.dates(data, '/student/advising.html'), rail, data, notices);
            timer.render();
        });
        await load();
        view.bind(this.api, load);
        schedule.bind();
        this.every(() => timer.render(), 1000);
    }
}
