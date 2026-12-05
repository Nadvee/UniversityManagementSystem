import { Component } from '../core/Component.js';

export class GradeReportTable extends Component {
    render(report, admin = false) {
        const { badge, button, esc, table } = this.dependencies;
        const status = { PUBLISHED: 'Published', DRAFT: 'Reopened', IN_PROGRESS: 'In progress' };
        const columns = [
            ['Semester', 'semester'], ['Code', 'code'], ['Course', 'name'], ['Credit', 'credit'],
            ...report.assessmentOptions.map(assessment => [assessment.name, row => {
                const mark = row.assessments.find(item => item.assessment === assessment.code);
                return mark ? esc(mark.obtained_marks + ' / ' + mark.total_marks) : '—';
            }]),
            ['Total', row => row.total_marks == null ? '—' : esc(row.obtained_marks + ' / ' + row.total_marks)],
            ['Percentage', row => row.percentage == null ? '—' : esc(Number(row.percentage).toFixed(4) + '%')],
            ['Grade', row => row.grade == null ? '—' : badge(row.grade)],
            ['Grade point', row => row.grade_point == null ? '—' : esc(Number(row.grade_point).toFixed(2))],
            ['Status', row => badge(status[row.status] || row.status)]
        ];
        if (admin) columns.push(['', row => row.status === 'PUBLISHED' ? button('Reopen', 'reopen-grade', row.id, 'light') : '']);
        return table(report.results, columns, 'No saved results yet.');
    }
}
