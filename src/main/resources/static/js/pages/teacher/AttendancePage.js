import { TeacherPage } from '../../core/TeacherPage.js';

export class AttendancePage extends TeacherPage {
    constructor() { super('attendance'); }

    async render() {
        const { content } = this.context;
        const { $, api, body, form, input, panel, select } = this.ui.bindings(this.api);
        const sections = await api('/teacher/sections');
        if (!sections.length) {
            content.innerHTML = panel('Class attendance',
                '<p class="empty">You have no assigned sections this semester.</p>');
            return;
        }

        const dateParts = new Intl.DateTimeFormat('en-GB', {
            timeZone: 'Asia/Dhaka', year: 'numeric', month: '2-digit', day: '2-digit'
        }).formatToParts();
        const { year, month, day } = Object.fromEntries(dateParts.map(part => [part.type, part.value]));
        const today = [year, month, day].join('-');
        const options = sections.map(section => [
            String(section.id), section.code + ' · Section ' + section.section_no
        ]);
        content.innerHTML = panel('Class attendance', body(
            '<form id="attendance-filters" class="form-grid">' +
            select('Section', 'section', options, options[0][0], 'attendance-section') +
            input('Class date', 'date', 'date', today, true, 'attendance-date') +
            '<div><button class="btn" type="submit">Load</button></div></form>'
        )) + '<div id="attendance-roster"></div>';
        const dateField = $('#attendance-date', content);
        dateField.min = '1000-01-01';
        dateField.max = today;
        const sectionLabels = new Map(options);
        form('#attendance-filters', ({ section, date }) => this.#loadRoster(section, sectionLabels.get(section), date));
    }

    async #loadRoster(section, label, date) {
        const { $, $$, api, body, esc, form, panel, table, toast } = this.ui.bindings(this.api);
        const roster = $('#attendance-roster', this.context.content);
        const path = '/teacher/sections/' + encodeURIComponent(section) + '/attendance?date=' + encodeURIComponent(date);
        roster.innerHTML = '<div class="loading" role="status">Loading roster…</div>';
        let students;
        try {
            students = await api(path);
        } catch (error) {
            roster.innerHTML = '<div class="alert error" role="alert">' + esc(error.message) + '</div>';
            return;
        }

        const detail = label + ' · ' + date;
        if (!students.length) {
            roster.innerHTML = panel('Attendance roster',
                '<p class="empty">This section has no confirmed enrollments.</p>', detail);
            return;
        }

        const statuses = [['PRESENT', 'Present'], ['ABSENT', 'Absent']];
        const columns = [['Student ID', 'login_id'], ['Name', 'full_name'], ['Attendance', student => {
            const name = esc(student.enrollment_id);
            const groupLabel = esc('Attendance for ' + student.full_name + ' (' + student.login_id + ')');
            const options = statuses.map(([value, label]) =>
                '<label><input type="radio" name="' + name + '" value="' + value + '" required' +
                (student.attendance_status === value ? ' checked' : '') + '>' + label + '</label>'
            ).join('');
            return '<div class="attendance-options" role="radiogroup" aria-label="' + groupLabel + '">' + options + '</div>';
        }]];
        roster.innerHTML = panel('Attendance roster',
            '<form id="attendance-marks">' + table(students, columns) +
            body('<div class="actions">' +
                '<button class="btn light" type="button" data-attendance-status="PRESENT">Mark all present</button>' +
                '<button class="btn light" type="button" data-attendance-status="ABSENT">Mark all absent</button>' +
                '<button class="btn" type="submit" data-pending-label="Saving…" data-success-label="Saved ✓" aria-live="polite">Save attendance</button></div>') + '</form>', detail);

        const bulkButtons = $$('[data-attendance-status]', roster);
        const radios = $$('input[type=radio]', roster);
        for (const button of bulkButtons) {
            button.addEventListener('click', () => {
                for (const radio of radios) radio.checked = radio.value === button.dataset.attendanceStatus;
                button.form.dispatchEvent(new Event('input', { bubbles: true }));
            });
        }
        form('#attendance-marks', async marks => {
            const controls = [...radios, ...bulkButtons];
            controls.forEach(control => { control.disabled = true; });
            try {
                const result = await api(path, { method: 'PUT', body: { marks } });
                toast(result.message);
            } finally {
                controls.forEach(control => { control.disabled = false; });
            }
        });
    }
}
