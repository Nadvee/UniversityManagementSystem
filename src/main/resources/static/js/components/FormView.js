import { Component } from '../core/Component.js';
import { ButtonFeedback } from './ButtonFeedback.js';
export class FormView extends Component {
    render(id, fn) {
        const { $, $$, formData, toast } = this.dependencies;
        const form = $(id);
        if (!form) return;
        let submitting = false;
        let edited = false;
        form.addEventListener('input', () => {
            edited = true;
            for (const button of $$('button[data-confirmed]', form)) ButtonFeedback.reset(button);
        });
        form.addEventListener('submit', async (e) => {
            e.preventDefault();
            const buttons = $$('button[type=submit],button:not([type])', form);
            const submitter = e.submitter ?? buttons[0];
            if (submitting || submitter?.disabled) return;
            const others = buttons.filter(button => button !== submitter && !button.disabled);
            submitting = true;
            edited = false;
            others.forEach(button => { button.disabled = true; });
            try {
                const result = await this.runBusy(() => ButtonFeedback.run(submitter, () => fn(formData(form), form)));
                const confirmation = submitter?.dataset?.successLabel;
                if (confirmation && result !== false && !edited) ButtonFeedback.confirm(submitter, confirmation);
            }
            catch (err) {
                toast(err.message, true);
            }
            finally {
                others.forEach(button => { button.disabled = false; });
                submitting = false;
            }
        });
    }
}
