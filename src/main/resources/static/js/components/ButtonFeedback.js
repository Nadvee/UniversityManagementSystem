export class ButtonFeedback {
    static #confirmations = new WeakMap();

    static reset(button) {
        const state = this.#confirmations.get(button);
        if (!state) return;
        clearTimeout(state.timer);
        button.textContent = state.label;
        delete button.dataset.confirmed;
        this.#confirmations.delete(button);
    }

    static confirm(button, message = 'Saved ✓') {
        if (!button?.isConnected) return;
        this.reset(button);
        const label = button.textContent;
        button.textContent = message;
        button.dataset.confirmed = '';
        this.#confirmations.set(button, { label, timer: setTimeout(() => this.reset(button), 2000) });
    }

    static async run(button, work) {
        if (!button) return work();
        if (button.disabled || button.ariaBusy === 'true') return;
        this.reset(button);
        const pendingLabel = button.dataset?.pendingLabel;
        const original = button.textContent;
        button.disabled = true;
        button.ariaBusy = 'true';
        if (pendingLabel) button.textContent = pendingLabel;
        try {
            return await work();
        } finally {
            if (pendingLabel) button.textContent = original;
            button.ariaBusy = null;
            button.disabled = false;
        }
    }
}
