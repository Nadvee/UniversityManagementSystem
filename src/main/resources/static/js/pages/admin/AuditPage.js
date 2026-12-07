import { AdminPage } from '../../core/AdminPage.js';

export class AuditPage extends AdminPage {
    constructor() { super('audit'); }

    async render() {
        const { content } = this.context;
        const { $, actions, api, badge, button, esc, fmtDate, panel, table } = this.ui.bindings(this.api);
        const columns = [
            ['Log ID', 'id'], ['Time', row => fmtDate(row.created_at)], ['Actor', 'actor'],
            ['Action', row => badge(row.action)], ['Entity', 'entity'], ['Record ID', 'entity_id'], ['Details', 'detail']
        ];
        let page = 1, pages = 1, changingPage = false;
        const load = this.watch(() => api('/admin/audit?page=' + page), data => {
            page = data.page;
            pages = data.pages;
            content.innerHTML = panel('Audit trail', table(data.items, columns, 'No activity has been logged yet.') +
                '<div class="pagination">' + button('Previous', 'audit-prev', '', 'light') +
                '<span role="status">Page ' + esc(page) + ' of ' + esc(pages) + ' · ' + esc(data.total) + ' records</span>' +
                button('Next', 'audit-next', '', 'light') + '</div>');
            $('[data-action=audit-prev]', content).disabled = page <= 1;
            $('[data-action=audit-next]', content).disabled = page >= pages;
        });
        actions(async action => {
            if (changingPage || (action !== 'audit-prev' && action !== 'audit-next')) return;
            const next = page + (action === 'audit-prev' ? -1 : 1);
            if (next < 1 || next > pages) return;
            const previous = page;
            page = next;
            changingPage = true;
            try {
                await load();
            } catch (error) {
                page = previous;
                throw error;
            } finally {
                changingPage = false;
            }
        });
        await load();
    }
}
