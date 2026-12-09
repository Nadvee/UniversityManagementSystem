import { TeacherPage } from '../../core/TeacherPage.js';
import { ButtonFeedback } from '../../components/ButtonFeedback.js';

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
                '<div><button type="button" class="btn light" id="grade-reload" data-pending-label="Loading…">Reload section</button></div></div>' +
                '<p id="grade-status" class="muted" role="status"></p>') + '<div id="grade-marks"></div>');

        const sectionInput = $('#grade-section', content);
        const reload = $('#grade-reload', content);
        const marks = $('#grade-marks', content);
        const status = $('#grade-status', content);
        let section = '', assessment = '', book, dirty = false, busy = false;

        const update = () => {
            sectionInput.disabled = busy;
            reload.disabled = busy || !section;
            const controls = $('#grade-mark-controls', marks);
            if (controls) controls.disabled = busy;
            status.textContent = !section ? 'Choose a section to enter marks.' : busy ? 'Updating gradebook…' :
                !book ? 'Load the gradebook for this section.' :
                !book.students.length ? 'This section has no confirmed students.' :
                'Saved marks appear in grade reports. A course grade appears once all five marks are recorded.';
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
                ]]) + body('<div class="actions"><button type="submit" class="btn" data-pending-label="Saving…" aria-live="polite">Save marks</button>' +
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
                ButtonFeedback.confirm($('button[type=submit]', marks));
                toast('Marks saved to grade reports.');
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
            ButtonFeedback.run(reload, () => load(section));
        }, { signal });
        update();
    }
}
