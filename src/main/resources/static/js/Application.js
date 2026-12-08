export class Application {
    #pages = {
        login: () => import('./pages/LoginPage.js').then(({ LoginPage }) => LoginPage),
        'mock-gateway': () => import('./pages/student/MockGatewayPage.js').then(({ MockGatewayPage }) => MockGatewayPage),
        'admin/dashboard': () => import('./pages/admin/AdminDashboardPage.js').then(({ AdminDashboardPage }) => AdminDashboardPage),
        'admin/teachers': () => import('./pages/admin/TeachersPage.js').then(({ TeachersPage }) => TeachersPage),
        'admin/students': () => import('./pages/admin/StudentsPage.js').then(({ StudentsPage }) => StudentsPage),
        'admin/teacher-requests': () => import('./pages/admin/TeacherRequestsPage.js').then(({ TeacherRequestsPage }) => TeacherRequestsPage),
        'admin/offerings': () => import('./pages/admin/OfferingsPage.js').then(({ OfferingsPage }) => OfferingsPage),
        'admin/advising-control': () => import('./pages/admin/AdvisingControlPage.js').then(({ AdvisingControlPage }) => AdvisingControlPage),
        'admin/alumni-card': () => import('./pages/admin/AlumniCardPage.js').then(({ AlumniCardPage }) => AlumniCardPage),
        'admin/permissions': () => import('./pages/admin/PermissionsPage.js').then(({ PermissionsPage }) => PermissionsPage),
        'admin/payments': () => import('./pages/admin/PaymentsOverviewPage.js').then(({ PaymentsOverviewPage }) => PaymentsOverviewPage),
        'admin/routine': () => import('./pages/admin/RoutineEditPage.js').then(({ RoutineEditPage }) => RoutineEditPage),
        'admin/audit': () => import('./pages/admin/AuditPage.js').then(({ AuditPage }) => AuditPage),
        'student/dashboard': () => import('./pages/student/StudentDashboardPage.js').then(({ StudentDashboardPage }) => StudentDashboardPage),
        'student/profile': () => import('./pages/ProfilePage.js').then(({ StudentProfilePage }) => StudentProfilePage),
        'student/rules': () => import('./pages/student/RulesPage.js').then(({ RulesPage }) => RulesPage),
        'student/payment': () => import('./pages/student/PaymentPage.js').then(({ PaymentPage }) => PaymentPage),
        'student/payment-receipt': () => import('./pages/student/PaymentReceiptPage.js').then(({ PaymentReceiptPage }) => PaymentReceiptPage),
        'student/advising': () => import('./pages/student/AdvisingPage.js').then(({ AdvisingPage }) => AdvisingPage),
        'student/pre-advising': () => import('./pages/student/PreAdvisingPage.js').then(({ PreAdvisingPage }) => PreAdvisingPage),
        'student/routine': () => import('./pages/student/RoutinePage.js').then(({ RoutinePage }) => RoutinePage),
        'student/drop': () => import('./pages/student/DropPage.js').then(({ DropPage }) => DropPage),
        'student/grade-report': () => import('./pages/student/GradeReportPage.js').then(({ GradeReportPage }) => GradeReportPage),
        'teacher/dashboard': () => import('./pages/teacher/TeacherDashboardPage.js').then(({ TeacherDashboardPage }) => TeacherDashboardPage),
        'teacher/profile': () => import('./pages/ProfilePage.js').then(({ TeacherProfilePage }) => TeacherProfilePage),
        'teacher/course-selection': () => import('./pages/teacher/CourseSelectionPage.js').then(({ CourseSelectionPage }) => CourseSelectionPage),
        'teacher/my-courses': () => import('./pages/teacher/MyCoursesPage.js').then(({ MyCoursesPage }) => MyCoursesPage),
        'teacher/attendance': () => import('./pages/teacher/AttendancePage.js').then(({ AttendancePage }) => AttendancePage),
        'teacher/grade-entry': () => import('./pages/teacher/GradeEntryPage.js').then(({ GradeEntryPage }) => GradeEntryPage)
    };

    async start() {
        const page = document.body.dataset.page || 'login';
        const area = location.pathname.split('/')[1];
        const key = !area || area.endsWith('.html') ? page : area + '/' + page;
        const loadPage = this.#pages[key];
        if (!loadPage) throw new Error('Unknown page.');
        const Page = await loadPage();
        return new Page().init();
    }
}

new Application().start().catch(error => {
    console.error(error);
    const app = document.querySelector('#app');
    if (app) app.textContent = 'The page could not load. Refresh to try again.';
});
