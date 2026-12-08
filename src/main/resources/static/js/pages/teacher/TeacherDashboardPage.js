import { TeacherPage } from '../../core/TeacherPage.js';
import { DashboardView } from '../../components/DashboardView.js';
import { DashboardSchedule } from '../../components/DashboardSchedule.js';

export class TeacherDashboardPage extends TeacherPage {
    constructor() { super('dashboard'); }

    async render() {
        const { content, ref, user } = this.context;
        const { api } = this.ui.bindings(this.api);
        const view = new DashboardView(this.ui);
        const schedule = new DashboardSchedule(this.ui, content, {
            title: 'Teaching schedule', href: '/teacher/my-courses.html'
        });
        const load = this.watch(() => Promise.all([api('/dashboard/me'), api('/notices')]), ([data, notices]) => {
            const routine = data.routine ?? [];
            const welcome = view.welcome({
                user, semester: ref.semesters.find(semester => semester.is_current)?.name,
                href: '/teacher/attendance.html', action: 'Take attendance',
                label: 'Weekly sessions', value: routine.length, metricHref: '/teacher/my-courses.html',
                detail: routine.length + ' weekly sessions across ' + data.assigned + ' assigned sections'
            });
            const stats = view.stats([
                { label: 'Assigned sections', value: data.assigned, hint: 'Current semester',
                    href: '/teacher/my-courses.html', icon: '▦' },
                { label: 'Pending choices', value: data.pending, hint: 'Draft and confirmed requests',
                    href: '/teacher/course-selection.html', icon: '▤' },
                { label: 'Teacher ID', value: user.login_id, hint: 'Faculty profile',
                    href: '/teacher/profile.html', icon: '♧' }
            ]);
            const rail = view.shortcuts([
                ['Course Selection', '/teacher/course-selection.html', '▤'],
                ['Grade Entry', '/teacher/grade-entry.html', '✓'],
                ['My Courses', '/teacher/my-courses.html', '▦']
            ]) + view.notices(notices);
            view.render(content, welcome + stats + schedule.render(routine) + view.dates(data), rail, data, notices);
        });
        await load();
        view.bind(this.api, load);
        schedule.bind();
    }
}
