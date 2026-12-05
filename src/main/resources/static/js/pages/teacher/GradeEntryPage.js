import { TeacherPage } from '../../core/TeacherPage.js';

export class GradeEntryPage extends TeacherPage {
    constructor() { super('grade-entry'); }

    async render() {
        const { content } = this.context;
        const { $, $$, api, post, body, esc, form, input, panel, select, table, toast } = this.ui.bindings(this.api);
        const { signal } = this.ui;
        const sections = await api('/teacher/sections');
        if (!sections.length) {
            content.innerHTML = panel('Assessment marks', '<p class="empty">You have no assigned sections this semester.</p>');
            return;
        }

        const sectionOptions = sections.map(s => [s.id, s.code + ' · Section ' + s.section_no + ' · ' + s.name]);
        content.innerHTML =
            panel('Assessment marks', body('<div class="form-grid two">' +
                select('Section', 'grade-section', [['', 'Choose a section'], ...sectionOptions]) +
                '<div><button type="button" class="btn light" id="grade-reload">Reload section</button></div></div>') +
                '<div id="grade-marks"></div>') +
            panel('Calculated grades', body('<p id="grade-status" class="muted" role="status"></p>' +
                '<ul id="grade-missing" class="muted" hidden></ul>' +
                '<button type="button" class="btn" id="grade-calculate">Calculate grades</button>') +
                '<div id="grade-results"></div>');

        const sectionInput = $('#grade-section', content);
        const reload = $('#grade-reload', content);
        const marks = $('#grade-marks', content);
        const status = $('#grade-status', content);
        const missingList = $('#grade-missing', content);
        const calculate = $('#grade-calculate', content);
        const results = $('#grade-results', content);
        let section = '', assessment = '', book, dirty = false, busy = false;

        const update = () => {
            sectionInput.disabled = busy;
            reload.disabled = busy || !section;
            const controls = $('#grade-mark-controls', marks);
            if (controls) controls.disabled = busy;
            calculate.disabled = busy || dirty || !book || book.missing.length > 0;
            status.textContent = !section ? 'Choose a section to enter marks.' : busy ? 'Updating gradebook…' :
                !book ? 'Load the gradebook for this section.' : dirty ? 'Save your changes before calculating.' :
                book.missing.length ? 'Complete the remaining marks to calculate grades.' :
                book.calculated ? 'Grades calculated.' : 'All marks are complete. Calculate grades to see the results.';
            const missing = book?.missing ?? [];
            missingList.hidden = dirty || busy || missing.length === 0;
            missingList.innerHTML = missing.map(message => '<li>' + esc(message) + '</li>').join('');
            results.innerHTML = book?.calculated && !dirty
                ? table(book.results, [['Student ID', 'loginId'], ['Name', 'fullName'], ['Total marks', 'totalMarks'],
                    ['Obtained marks', 'obtainedMarks'], ['Percentage', row => esc(Number(row.percentage).toFixed(4) + '%')],
                    ['Grade', 'grade'], ['Grade point', row => esc(Number(row.gradePoint).toFixed(2))]])
                : '';
        };

        const run = async action => {
            if (busy) return;
            busy = true;
            update();
            try {
                await action();
            } catch (error) {
                toast(error.message, true);
            } finally {
                busy = false;
                update();
            }
        };

        const renderMarks = () => {
            marks.innerHTML = '';
            if (!book || !book.students.length) return;

            const options = book.assessmentOptions.map(a => [a.code, a.name]);
            const total = book.assessments.find(a => a.assessment === assessment)?.total_marks ?? '';
            const saved = new Map(book.marks.filter(m => m.assessment === assessment)
                .map(m => [m.student_id, m.obtained_marks]));
            marks.innerHTML = '<form id="grade-marks-form"><fieldset id="grade-mark-controls" class="grade-mark-controls">' +
                body('<div class="form-grid two">' + select('Assessment', 'grade-assessment', options, assessment) +
                    input('Total marks', 'grade-total', 'number', total) + '</div>' +
                    '<p class="muted">Enter 0 for a zero score. Leave marks blank to finish them later.</p>') +
                table(book.students, [['Student ID', 'login_id'], ['Name', 'full_name'], ['Obtained marks', student =>
                    '<input class="search-input grade-mark-input" type="number" min="0" step="0.01" name="mark-' +
                    esc(student.student_id) + '" value="' + esc(saved.get(student.student_id) ?? '') +
                    '" aria-label="' + esc('Obtained marks for ' + student.login_id) + '">'
                ]]) + body('<div class="actions"><button type="submit" class="btn">Save marks</button>' +
                    '<button type="button" class="btn light" id="grade-discard">Discard unsaved changes</button></div>') +
                '</fieldset></form>';
            const totalInput = $('#grade-total', marks);
            const picker = $('#grade-assessment', marks);
            const inputs = $$('.grade-mark-input', marks);
            const discard = $('#grade-discard', marks);
            totalInput.min = '0.01';
            totalInput.max = '10000';
            totalInput.step = '0.01';
            const updateMaximum = () => {
                for (const field of inputs) field.max = totalInput.value || '10000';
            };
            updateMaximum();
            $('#grade-marks-form', marks).addEventListener('input', event => {
                if (event.target === picker) return;
                dirty = true;
                discard.disabled = false;
                updateMaximum();
                update();
            });
            picker.addEventListener('change', () => {
                if (dirty) {
                    picker.value = assessment;
                    toast('Save or discard your changes before switching assessments.', true);
                    return;
                }
                assessment = picker.value;
                renderMarks();
                update();
            });
            discard.disabled = true;
            discard.addEventListener('click', () => {
                dirty = false;
                renderMarks();
                update();
            });
            form('#grade-marks-form', values => run(async () => {
                const entries = book.students.map(student => {
                    const value = values['mark-' + student.student_id];
                    return { studentId: student.student_id, obtainedMarks: value === '' ? null : value };
                });
                book = await post('/teacher/grades/save', {
                    sectionId: Number(section), assessment, totalMarks: values['grade-total'],
                    marks: entries, revision: book.revision
                });
                dirty = false;
                renderMarks();
                toast('Marks saved.');
            }));
        };

        const load = next => run(async () => {
            section = next;
            book = undefined;
            renderMarks();
            update();
            if (section) {
                book = await api('/teacher/sections/' + encodeURIComponent(section) + '/gradebook');
                if (!book.assessmentOptions.some(option => option.code === assessment)) {
                    assessment = book.assessmentOptions[0].code;
                }
                renderMarks();
            }
        });
        sectionInput.addEventListener('change', () => {
            if (dirty) {
                sectionInput.value = section;
                toast('Save or discard your changes before switching sections.', true);
                return;
            }
            load(sectionInput.value);
        }, { signal });
        reload.addEventListener('click', () => {
            if (dirty) {
                toast('Save or discard your changes before reloading.', true);
                return;
            }
            load(section);
        }, { signal });
        calculate.addEventListener('click', () => run(async () => {
            book = await post('/teacher/grades/calculate', { sectionId: Number(section), revision: book.revision });
        }), { signal });
        update();
    }
}
