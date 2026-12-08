import { Component } from '../core/Component.js';

export class DashboardSearch extends Component {
    #items = [];
    #updateResults;

    update(data, notices) {
        this.#items = [
            ...(data.routine || []).map(row => ({
                label: row.name || row.code, detail: [row.code, row.day, row.start_time.slice(0, 5), row.room, row.faculty].filter(Boolean).join(' · '),
                kind: 'Class', day: row.day
            })),
            ...notices.map(row => ({ label: row.title, detail: row.category, keywords: row.body, kind: 'Notice', notice: row.id })),
            ...(data.tasks || []).map(row => ({ label: row.title, detail: row.due_date || '', kind: 'Task', task: row.id }))
        ];
        this.#updateResults?.();
    }

    open() {
        const { $, $$, modal, esc } = this.dependencies;
        const pages = $$('.nav-items a').map(link => ({
            label: $('.nav-text', link).textContent, kind: 'Page', href: link.getAttribute('href')
        }));
        const dialog = modal('Search dashboard',
            '<input id="dashboard-query" class="search-input" type="search" placeholder="Search pages, classes, notices or tasks" ' +
            'aria-label="Search pages, classes, notices or tasks" aria-controls="dashboard-results" autocomplete="off">' +
            '<ul id="dashboard-results" class="dashboard-results"></ul><p id="dashboard-search-count" role="status"></p>');
        dialog.classList.add('dashboard-search-dialog');
        dialog.setAttribute('aria-label', 'Search dashboard');
        const query = $('#dashboard-query', dialog);
        const list = $('#dashboard-results', dialog);
        let matches = [];
        const paint = () => {
            const words = query.value.trim().toLowerCase().split(/\s+/).filter(Boolean);
            matches = words.length ? [...pages, ...this.#items].filter(item => {
                const text = [item.label, item.detail, item.kind, item.keywords].join(' ').toLowerCase();
                return words.every(word => text.includes(word));
            }) : pages;
            const html = matches.map((item, index) => {
                const itemTag = item.href ? '<a href="' + esc(item.href) + '"' : '<button type="button"';
                return '<li>' + itemTag + ' data-result="' + index + '"><span><strong>' + esc(item.label) + '</strong>' +
                    (item.detail ? '<small>' + esc(item.detail) + '</small>' : '') + '</span><span class="result-kind">' +
                    item.kind + '</span>' + (item.href ? '</a>' : '</button>') + '</li>';
            }).join('');
            if (list.innerHTML !== html) {
                if (list.contains(document.activeElement)) query.focus();
                list.innerHTML = html;
            }
            $('#dashboard-search-count', dialog).textContent = matches.length ?
                matches.length + (matches.length === 1 ? ' result' : ' results') : 'No matching results.';
        };
        this.#updateResults = paint;
        paint();
        query.focus();
        query.addEventListener('input', paint);
        list.addEventListener('click', event => {
            const button = event.target.closest('button[data-result]');
            if (!button) return;
            const item = matches[Number(button.dataset.result)];
            dialog.close();
            if (item.task != null) {
                document.getElementById('task-edit-' + item.task)?.click();
                return;
            }
            let target;
            if (item.day) {
                target = document.getElementById('dashboard-day-' + item.day);
                target?.click();
            } else if (item.notice != null) {
                target = document.getElementById('dashboard-notice-' + item.notice);
                if (target) target.closest('details').open = true;
            }
            target?.focus({ preventScroll: true });
            target?.scrollIntoView({ block: 'center' });
        });
        dialog.addEventListener('keydown', event => {
            if (event.key === 'Escape') {
                event.preventDefault();
                dialog.close();
                return;
            }
            const results = $$('[data-result]', list);
            if (event.key === 'Enter' && event.target === query) {
                event.preventDefault();
                results[0]?.click();
            }
            if (!results.length || !['ArrowDown', 'ArrowUp'].includes(event.key)) return;
            event.preventDefault();
            const index = results.indexOf(document.activeElement);
            if (event.key === 'ArrowUp' && index === 0) query.focus();
            else results[event.key === 'ArrowDown' ? (index + 1) % results.length :
                (index < 0 ? results.length - 1 : index - 1)].focus();
        });
        dialog.addEventListener('close', () => { if (this.#updateResults === paint) this.#updateResults = undefined; }, { once: true });
    }
}
