import { StudentPage } from '../../core/StudentPage.js';

export class MockGatewayPage extends StudentPage {
    constructor() { super('mock-gateway'); }

    async render() {
        const { content } = this.context;
        const { $, actions, api, body, button, esc, money, panel, post, select } = this.ui.bindings(this.api);
        const id = new URLSearchParams(location.search).get('payment') ?? '';
        if (!/^\d+$/.test(id)) throw new Error('Start a transaction from the Payment page.');
        const payment = await api('/payment/session/' + id);
        const receipt = '/student/payment-receipt.html?id=' + id;
        if (payment.status !== 'INITIATED') {
            location.replace(receipt);
            return;
        }
        content.innerHTML = '<div class="alert warning">Demo transaction. No money will be charged.</div>' +
            panel('Mock Payment Gateway', body('<p>' + esc(payment.tran_id) + '</p><h3>' + money(payment.amount) + '</h3>' +
                select('Payment method', 'mock-method', [['Card', 'Card'], ['bKash', 'bKash'], ['Nagad', 'Nagad']]) +
                '<div class="actions layout-10">' + button('Success', 'mock-success') +
                button('Fail', 'mock-fail', '', 'light') + button('Cancel', 'mock-cancel', '', 'danger') + '</div>'));
        let submitting = false;
        actions(async action => {
            if (!action.startsWith('mock-') || submitting) return;
            submitting = true;
            try {
                await post('/payment/mock/' + action.slice(5), { paymentId: Number(id), method: $('#mock-method').value });
                location.assign(receipt);
            } finally { submitting = false; }
        });
    }
}
