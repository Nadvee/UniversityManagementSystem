import { AdminPage } from '../../core/AdminPage.js';

export class PaymentsOverviewPage extends AdminPage {
    constructor() { super('payments'); }

    async render() {
        const { content } = this.context;
        const { actions, api, badge, body, button, esc, fmtDate, form, metric, modal, money, panel, post, table } =
            this.ui.bindings(this.api);
        let query = '', refunds = [];
        const load = this.watch(() => api('/admin/payments?' + new URLSearchParams({ q: query })), data => {
            refunds = data.refunds;
            content.innerHTML = '<div class="metrics">' +
                metric('Collected', money(data.totals.collected), 'Recorded successful transactions', 'green') +
                metric('Outstanding', money(data.totals.outstanding), 'Active unpaid course fees', 'gold') +
                metric('Refund pending', data.totals.refund_pending_count, 'Courses awaiting a refund record') + '</div>' +
                panel('Payment transactions', body('<form id="payment-search" class="actions">' +
                    '<input class="search-input search-narrow" name="q" value="' + esc(query) +
                    '" placeholder="Search student ID" aria-label="Student ID"><button class="btn light">Search</button></form>') +
                    table(data.payments, [['Student ID', 'login_id'], ['Name', 'full_name'], ['Transaction', 'tran_id'],
                        ['Amount', row => money(row.amount)], ['Gateway', 'gateway'], ['Method', 'method'],
                        ['Status', row => badge(row.status)], ['Date', row => fmtDate(row.created_at)]])) +
                panel('Refund pending', table(refunds, [['Student ID', 'login_id'], ['Course', 'course_code'],
                    ['Amount', row => money(row.amount)], ['', row => button('Mark refunded', 'refund-complete', row.id)]])) +
                panel('Completed refunds', table(data.completedRefunds, [['Student ID', 'login_id'], ['Course', 'course_code'],
                    ['Amount', row => money(row.amount)], ['Completed', row => fmtDate(row.completed_at)],
                    ['Recorded by', 'completed_by_name'], ['Note', 'note']]));
            form('#payment-search', async data => { query = data.q.trim(); await load(); });
        });
        actions(async (action, id) => {
            if (action !== 'refund-complete') return;
            const row = refunds.find(refund => refund.id === Number(id));
            if (!row) return;
            const dialog = modal('Record refund', '<p>Record ' + money(row.amount) + ' for <strong>' + esc(row.login_id) +
                '</strong> · ' + esc(row.course_code) + '. This is a record-only action.</p>' +
                '<form id="refund-form"><div class="field"><label for="refund-note">Receipt or note</label>' +
                '<input id="refund-note" name="note" maxlength="500"></div>' +
                '<p><label><input type="checkbox" name="cashPaid" required> Confirm this refund record.</label></p>' +
                '<button class="btn" type="submit">Record refund</button></form>');
            form('#refund-form', async data => {
                await post('/admin/refunds/' + id + '/complete', { cashPaid: data.cashPaid === 'on', note: data.note });
                dialog.close();
                await load();
            });
        });
        await load();
    }
}
