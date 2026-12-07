import { StudentPage } from '../../core/StudentPage.js';

export class PaymentPage extends StudentPage {
    constructor() { super('payment'); }

    async render() {
        const { content } = this.context;
        const { $, $$, api, badge, body, esc, fmtDate, form, metric, money, panel, post, table } = this.ui.bindings(this.api);
        const load = this.watch(() => Promise.all([api('/payment/invoice'), api('/payment/history')]), ([invoice, history]) => {
            const { total_amount: total = 0, paid_amount: paid = 0 } = invoice.invoices[0] ?? {};
            const canPay = invoice.items.some(row => row.status === 'UNPAID');
            content.innerHTML = '<div class="metrics">' + metric('Total payable', money(total), 'Active course fees') +
                metric('Paid', money(paid), 'Active course fees', 'green') +
                metric('Due', money(total - paid), 'Remaining tuition', 'gold') + '</div>' +
                panel('Course fees', '<form id="pay-form">' + table(invoice.items, [
                    ['Select', row => row.status === 'UNPAID' ? '<input type="checkbox" name="item" value="' +
                        esc(row.id) + '" aria-label="Pay for ' + esc(row.course_code) + '">' : ''],
                    ['Code', 'course_code'], ['Course', 'course_name'], ['Credit', 'credit'],
                    ['Amount', row => money(row.amount)], ['Status', row => badge(row.status)]
                ], 'No course fees yet.') + (canPay ? body('<div class="actions">' +
                    '<button type="button" class="btn light" id="select-unpaid">Select all unpaid</button>' +
                    '<button type="submit" class="btn">Pay now</button></div>') : '') + '</form>',
                'Tuition is ৳5,000 per credit. This portal uses a mock gateway.') +
                panel('Payment history', table(history, [
                    ['Date', row => fmtDate(row.created_at)], ['Transaction', 'tran_id'], ['Amount', row => money(row.amount)],
                    ['Method', 'method'], ['Status', row => badge(row.status)], ['', row => {
                        const id = encodeURIComponent(row.id);
                        return row.status === 'INITIATED' && row.gateway === 'MOCK'
                            ? '<a class="btn small" href="/mock-gateway.html?payment=' + id + '">Resume</a>'
                            : '<a class="btn small light" href="/student/payment-receipt.html?id=' + id + '">Receipt</a>';
                    }]
                ], 'No payments yet.'));
            $('#select-unpaid', content)?.addEventListener('click', () => {
                for (const checkbox of $$('input[name=item]', content)) checkbox.checked = true;
            });
            form('#pay-form', async (_, element) => {
                const itemIds = $$('input[name=item]:checked', element).map(input => Number(input.value));
                const payment = await post('/payment/initiate', { itemIds });
                location.assign(payment.redirectUrl);
            });
        });
        await load();
    }
}
