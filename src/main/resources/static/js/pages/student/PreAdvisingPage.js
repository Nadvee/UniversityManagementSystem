import { StudentPage } from '../../core/StudentPage.js';

export class PreAdvisingPage extends StudentPage {
    constructor() { super('pre-advising'); }

    async render() {
        const { content } = this.context;
        const { $, $$, actions, api, body, button, courseColumns, esc, form, panel, post, table, toast } = this.ui.bindings(this.api);
        const { signal } = this.ui;
        const fields = [
            ['dept', 'Department'], ['faculty', 'Faculty name'], ['courseName', 'Course name'], ['courseCode', 'Course code']
        ];
        const filters = fields.map(([name, label]) => '<div class="field"><label for="pre-' + name + '">' + label +
            '</label><input id="pre-' + name + '" name="' + name + '" list="pre-' + name + '-options" autocomplete="off">' +
            '<datalist id="pre-' + name + '-options"></datalist></div>').join('');

        $('#subtitle').textContent = 'Build a course shortlist before advising opens. Adding a section here does not reserve a seat.';
        content.innerHTML =
            panel('Find courses', body('<form id="pre-search" class="form-grid">' + filters +
                '<div class="full"><button type="submit" class="btn">Search courses</button></div></form>')) +
            panel('Offered courses', '<div id="pre-results" aria-live="polite"></div>') +
            panel('Your pre-advising list', '<div id="pre-saved"></div>', '',
                '<a href="/student/advising.html">Go to advising</a>');

        const results = $('#pre-results', content);
        const saved = $('#pre-saved', content);
        const columns = [...courseColumns.slice(0, 1), ['Section', 'section_no'], ...courseColumns.slice(1)];
        let matches = null;
        let savedIds = new Set();

        const paintResults = () => {
            results.innerHTML = matches === null ? '<p class="empty">Enter a filter to search offered courses.</p>'
                : table(matches, [...columns, ['Prerequisites', 'prerequisites'],
                    ['Seats', row => esc(row.available + ' / ' + row.capacity)],
                    ['', row => savedIds.has(row.id) ? '<span class="muted">Added</span>' :
                        button('Add to list', 'pre-add', row.id)]], 'No courses match these filters.');
        };
        paintResults();

        const refresh = this.watch(() => api('/pre-advising/my-list'), rows => {
            savedIds = new Set(rows.map(row => row.id));
            saved.innerHTML = table(rows, [...columns, ['Warnings', row => row.warnings.map(warning =>
                '<span class="badge warn">' + esc(warning) + '</span>').join('<br>')],
                ['', row => button('Remove', 'pre-remove', row.id, 'light')]], 'Your pre-advising list is empty.') +
                (rows.length ? body('<strong>Total credit: ' + rows.reduce((total, row) => total + Number(row.credit), 0) + '</strong>') : '');
            paintResults();
        }, { root: () => saved });

        form('#pre-search', async values => {
            const query = new URLSearchParams(Object.entries(values).map(([key, value]) => [key, value.trim()])
                .filter(([, value]) => value));
            matches = query.size ? await api('/pre-advising/offered?' + query) : null;
            paintResults();
        });
        actions(async (action, id) => {
            if (action === 'pre-add') {
                const { message } = await post('/pre-advising/add', { sectionId: Number(id) });
                await refresh();
                toast(message);
            }
            if (action === 'pre-remove') {
                await api('/pre-advising/' + id, { method: 'DELETE' });
                await refresh();
                toast('Removed from your pre-advising list.');
            }
        });
        for (const input of $$('#pre-search input', content)) {
            this.#suggestions(input, $('#pre-' + input.name + '-options', content), api);
        }
        await refresh();
    }

    #suggestions(input, options, api) {
        const { signal } = this.ui;
        let timeout, latest = 0;
        input.addEventListener('input', () => {
            const request = ++latest;
            clearTimeout(timeout);
            options.replaceChildren();
            const q = input.value.trim();
            if (!q) return;
            timeout = setTimeout(async () => {
                try {
                    const values = await api('/pre-advising/suggest?' + new URLSearchParams({ type: input.name, q }));
                    if (signal.aborted || request !== latest) return;
                    options.replaceChildren(...values.map(value => {
                        const option = document.createElement('option');
                        option.value = value;
                        return option;
                    }));
                } catch {
                    // The search form remains usable if suggestions are unavailable.
                }
            }, 220);
        }, { signal });
        signal.addEventListener('abort', () => clearTimeout(timeout), { once: true });
    }
}
