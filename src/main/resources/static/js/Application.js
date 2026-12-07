import { LoginPage } from './pages/LoginPage.js';
import { AdminDashboardPage } from './pages/admin/AdminDashboardPage.js';
import { AdvisingControlPage } from './pages/admin/AdvisingControlPage.js';
import { AlumniCardPage } from './pages/admin/AlumniCardPage.js';
import { AuditPage } from './pages/admin/AuditPage.js';
import { OfferingsPage } from './pages/admin/OfferingsPage.js';
import { PermissionsPage } from './pages/admin/PermissionsPage.js';
import { PaymentsOverviewPage } from './pages/admin/PaymentsOverviewPage.js';
import { RoutineEditPage } from './pages/admin/RoutineEditPage.js';
import { StudentsPage } from './pages/admin/StudentsPage.js';
import { TeacherRequestsPage } from './pages/admin/TeacherRequestsPage.js';
import { TeachersPage } from './pages/admin/TeachersPage.js';
import { AdvisingPage } from './pages/student/AdvisingPage.js';
import { DropPage } from './pages/student/DropPage.js';
import { GradeReportPage } from './pages/student/GradeReportPage.js';
import { MockGatewayPage } from './pages/student/MockGatewayPage.js';
import { PaymentPage } from './pages/student/PaymentPage.js';
import { PaymentReceiptPage } from './pages/student/PaymentReceiptPage.js';
import { PreAdvisingPage } from './pages/student/PreAdvisingPage.js';
import { RoutinePage } from './pages/student/RoutinePage.js';
import { RulesPage } from './pages/student/RulesPage.js';
import { StudentDashboardPage } from './pages/student/StudentDashboardPage.js';
import { AttendancePage } from './pages/teacher/AttendancePage.js';
import { CourseSelectionPage } from './pages/teacher/CourseSelectionPage.js';
import { GradeEntryPage } from './pages/teacher/GradeEntryPage.js';
import { MyCoursesPage } from './pages/teacher/MyCoursesPage.js';
import { TeacherDashboardPage } from './pages/teacher/TeacherDashboardPage.js';
export class Application {
    #pages = {
        login: LoginPage,
        'mock-gateway': MockGatewayPage,
        'admin/dashboard': AdminDashboardPage,
        'admin/teachers': TeachersPage,
        'admin/students': StudentsPage,
        'admin/teacher-requests': TeacherRequestsPage,
        'admin/offerings': OfferingsPage,
        'admin/advising-control': AdvisingControlPage,
        'admin/alumni-card': AlumniCardPage,
        'admin/permissions': PermissionsPage,
        'admin/payments': PaymentsOverviewPage,
        'admin/routine': RoutineEditPage,
        'admin/audit': AuditPage,
        'student/dashboard': StudentDashboardPage,
        'student/rules': RulesPage,
        'student/payment': PaymentPage,
        'student/payment-receipt': PaymentReceiptPage,
        'student/advising': AdvisingPage,
        'student/pre-advising': PreAdvisingPage,
        'student/routine': RoutinePage,
        'student/drop': DropPage,
        'student/grade-report': GradeReportPage,
        'teacher/dashboard': TeacherDashboardPage,
        'teacher/course-selection': CourseSelectionPage,
        'teacher/my-courses': MyCoursesPage,
        'teacher/attendance': AttendancePage,
        'teacher/grade-entry': GradeEntryPage
    };
    start() { const page = document.body.dataset.page || 'login'; const area = location.pathname.split('/')[1]; const key = area.endsWith('.html') ? page : area + '/' + page; const Page = this.#pages[key]; if (!Page)
        throw new Error('Unknown page.'); return new Page().init(); }
}
new Application().start();
