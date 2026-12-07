import { StudentPage } from '../../core/StudentPage.js';

export class PaymentReceiptPage extends StudentPage {
    constructor() { super('payment-receipt'); }

    async render() {
        const { api, badge, body, button, esc, fmtDate, money, panel, table } = this.ui.bindings(this.api);
        const id = new URLSearchParams(location.search).get('id') ?? '';
        if (!/^\d+$/.test(id)) throw new Error('Choose a transaction from Payment history.');
        const { payment, items } = await api('/payment/receipt/' + id);
        const detail = body('<h3>University of Mirpur</h3><p>' + badge(payment.status) + '</p>' +
            '<p><strong>' + esc(payment.full_name) + '</strong> · ' + esc(payment.login_id) + '</p>' +
            '<p>Transaction ' + esc(payment.tran_id) + '<br>' + esc(fmtDate(payment.paid_at || payment.created_at)) +
            '<br>Method ' + esc(payment.method || '—') + '</p>');
        this.context.content.innerHTML = panel('Payment receipt', detail + table(items, [
            ['Course code', 'course_code'], ['Course', 'course_name'], ['Credit', 'credit'], ['Amount', row => money(row.amount)]
        ]) + body('<h3>Total ' + money(payment.amount) + '</h3>' +
            (payment.gateway === 'MOCK' ? '<p class="muted">Mock payment receipt. No money was collected.</p>' : '') +
            '<div class="actions">' + button('Print / Save PDF', 'print') +
            '<a class="btn light" href="/student/payment.html">Back to Payment</a></div>'));
    }
}
