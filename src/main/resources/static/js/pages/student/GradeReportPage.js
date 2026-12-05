import { StudentPage } from '../../core/StudentPage.js';
import { GradeReportTable } from '../../components/GradeReportTable.js';

export class GradeReportPage extends StudentPage {
    constructor() { super('grade-report'); }

    async render() {
        const { content, ref } = this.context;
        const { $, api, body, metric, panel, select, toast } = this.ui.bindings(this.api);
        const gradeTable = new GradeReportTable(this.ui);
        $('#subtitle').textContent = 'View your assessment marks, course grades and CGPA.';
        content.innerHTML = panel('Academic record', body(select('Semester', 'grade-semester',
            [['', 'All semesters'], ...ref.semesters.map(semester => [semester.id, semester.name])]) +
            '<div class="metrics layout-7" id="grade-summary"></div>') + '<div id="grade-report-table"></div>');
        const semester = $('#grade-semester', content);
        const summary = $('#grade-summary', content);
        const table = $('#grade-report-table', content);
        const format = value => value == null ? 'N/A' : Number(value).toFixed(2);
        const load = this.watch(
            () => api('/grades' + (semester.value ? '?semesterId=' + encodeURIComponent(semester.value) : '')),
            report => {
                summary.innerHTML = metric('CGPA', format(report.cgpa), 'Latest published attempt per course', 'green') +
                    metric('SGPA', format(report.sgpa), semester.value ? 'Selected semester' : 'All displayed results');
                table.innerHTML = gradeTable.render(report);
            }
        );
        semester.addEventListener('change', () => load().catch(error => toast(error.message, true)), { signal: this.ui.signal });
        await load();
    }
}
