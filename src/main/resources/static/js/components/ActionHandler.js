import { Component } from '../core/Component.js';
import { ButtonFeedback } from './ButtonFeedback.js';
export class ActionHandler extends Component {
    #handlers = [];
    #listening = false;
    render(handler) {
        this.#handlers.push(handler);
        if (this.#listening)
            return;
        this.#listening = true;
        document.addEventListener('click', async (event) => {
            const button = event.target.closest('[data-action]');
            if (!button || button.disabled)
                return;
            try {
                await this.runBusy(() => ButtonFeedback.run(button, async () => {
                    for (const callback of this.#handlers) await callback(button.dataset.action, button.dataset.id, button);
                }));
            }
            catch (error) {
                this.dependencies.toast(error.message, true);
            }
        }, { signal: this.signal });
    }
}
