import { Component } from '../core/Component.js';
import { ButtonFeedback } from './ButtonFeedback.js';

const dueFormat = new Intl.DateTimeFormat('en-GB', { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' });

export class DashboardTasks extends Component {
    #rows = [];

    render(tasks) {
        const { esc } = this.dependencies;
        this.#rows = tasks;
        const done = tasks.filter(task => task.completed).length;
        const rows = tasks.map(task => {
            const id = esc(task.id);
            const due = task.due_date ? '<time datetime="' + esc(task.due_date) + '">Due ' +
                esc(dueFormat.format(new Date(task.due_date + 'T12:00:00Z'))) + '</time>' : '';
            return '<li><button type="button" class="task-check" role="checkbox" aria-checked="' + Boolean(task.completed) +
                '" aria-label="' + esc(task.title) + '" data-action="task-check" data-id="' + id + '" id="task-check-' + id +
                '"><span aria-hidden="true">' + (task.completed ? '✓' : '') + '</span></button>' +
                '<button type="button" class="task-edit" id="task-edit-' + id + '" data-action="task-edit" data-id="' + id +
                '" aria-label="Edit ' + esc(task.title) + '"><span><strong>' + esc(task.title) + '</strong>' + due +
                '</span><span class="task-more" aria-hidden="true">···</span></button></li>';
        }).join('');
        return '<section class="panel dashboard-tasks"><div class="panel-head"><h2>To-do list</h2>' +
            (tasks.length ? '<span class="task-count">' + done + ' of ' + tasks.length + ' done</span>' : '') + '</div>' +
            '<div class="panel-body">' + (tasks.length ? '<progress class="task-progress" aria-label="Task completion" value="' +
                done + '" max="' + tasks.length + '"></progress><ul class="task-list">' + rows + '</ul>' :
                '<p class="dashboard-empty">No tasks yet.</p>') +
            '<button type="button" class="btn task-add" id="dashboard-task-add" data-action="task-add">+ Add task</button></div></section>';
    }

    bind(api, refresh) {
        const { actions, $ } = this.dependencies;
        actions(async (action, id) => {
            if (action === 'task-add') this.#editor(null, api, refresh);
            if (action !== 'task-edit' && action !== 'task-check') return;
            const task = this.#rows.find(row => String(row.id) === id);
            if (!task) return;
            if (action === 'task-edit') return this.#editor(task, api, refresh);
            await api.request('/dashboard/tasks/' + task.id, { method: 'PATCH', body: { completed: !task.completed } });
            await refresh();
            $('#task-check-' + task.id)?.focus({ preventScroll: true });
        });
    }

    #editor(task, api, refresh) {
        const { $, esc, modal, toast } = this.dependencies;
        const title = task ? 'Edit task' : 'Add task';
        const dialog = modal(title, '<form id="dashboard-task-form"><fieldset>' +
            '<div class="field"><label for="task-title">Task name</label><input id="task-title" name="title" required maxlength="160" value="' +
            esc(task?.title) + '"></div><div class="field"><label for="task-date">Due date (optional)</label>' +
            '<input type="date" id="task-date" name="dueDate" min="1000-01-01" max="9999-12-31" value="' + esc(task?.due_date) + '"></div>' +
            '<div class="task-form-actions"><button type="submit" class="btn" data-pending-label="Saving…">' + (task ? 'Save changes' : 'Add task') + '</button>' +
            (task ? '<button type="submit" value="delete" formnovalidate class="btn danger" data-pending-label="Deleting…">Delete task</button>' : '') +
            '</div></fieldset></form>');
        dialog.classList.add('dashboard-task-dialog');
        dialog.setAttribute('aria-label', title);
        const titleInput = $('#task-title', dialog);
        titleInput.focus();
        titleInput.addEventListener('input', () => titleInput.setCustomValidity(''));
        const fields = $('fieldset', dialog);
        $('form', dialog).addEventListener('submit', async event => {
            event.preventDefault();
            if (fields.disabled) return;
            const remove = event.submitter?.value === 'delete';
            const name = titleInput.value.trim();
            if (!remove && !name) {
                titleInput.setCustomValidity('Enter a task name.');
                titleInput.reportValidity();
                return;
            }
            const dueDate = $('#task-date', dialog).value || null;
            fields.disabled = true;
            try {
                await this.runBusy(() => ButtonFeedback.run(event.submitter ?? $('button[type=submit]', fields), async () => {
                    if (remove) await api.request('/dashboard/tasks/' + task.id, { method: 'DELETE' });
                    else if (task) await api.request('/dashboard/tasks/' + task.id, { method: 'PUT', body: { title: name, dueDate } });
                    else await api.post('/dashboard/tasks', { title: name, dueDate });
                    dialog.close();
                    await refresh();
                }));
                $(task && !remove ? '#task-edit-' + task.id : '#dashboard-task-add')?.focus({ preventScroll: true });
            } catch (error) {
                toast(error.message, true);
            } finally {
                fields.disabled = false;
            }
        }, { signal: this.signal });
    }
}
