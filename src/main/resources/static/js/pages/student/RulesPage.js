import { StudentPage } from '../../core/StudentPage.js';

export class RulesPage extends StudentPage {
    constructor() { super('rules'); }

    async render() {
        const { content } = this.context;
        const { api, badge, body, esc, metric, panel, table } = this.ui.bindings(this.api);
        const load = this.watch(() => api('/rules/current'), ({ rules, bands, band }) => {
            content.innerHTML = '<div class="metrics">' +
                metric('Minimum credits', band.min_credit, 'Your credit band') +
                metric('Maximum credits', band.max_credit, 'Your credit band') +
                metric('Advising deadline', rules.advising_deadline ?? '—', 'Current semester') +
                metric('Drop deadline', rules.drop_deadline ?? '—', 'Current semester') +
                '</div>' + panel('Credit limits by academic standing', table(bands, [
                    ['Standing', row => esc(row.status_label) + (row.id === band.id ? ' ' + badge('Your band') : '')],
                    ['CGPA', row => row.min_cgpa == null ? 'N/A' : esc(row.min_cgpa + ' – ' + row.max_cgpa)],
                    ['Minimum', 'min_credit'], ['Maximum', 'max_credit']
                ])) + panel('Advising and drop rules', body(
                    '<h3>Prerequisites</h3><p>' + esc(rules.prerequisite_rules_text) + '</p>' +
                    '<h3>Course drops</h3><p>' + esc(rules.drop_rules_text) + '</p>'
                ));
        });
        await load();
    }
}
