import { Component } from '../core/Component.js';
export class FormValues extends Component {
    render(form) { return Object.fromEntries(new FormData(form)); }
}
