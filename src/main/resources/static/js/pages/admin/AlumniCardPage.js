import { AlumniCard } from '../../components/AlumniCard.js';
import { AdminPage } from '../../core/AdminPage.js';

export class AlumniCardPage extends AdminPage {
    constructor() { super('alumni-card'); }

    async render() {
        const { content, ref } = this.context;
        const { $, body, esc, input, panel } = this.ui.bindings();
        const { signal } = this.ui;
        const logo = $('#workspace-sidebar .university-logo');
        await logo.decode();
        if (signal.aborted) return;
        const departments = ref.departments.map(department =>
            '<option value="' + esc(department.name) + '">' + esc(department.code) + '</option>'
        ).join('');
        const form = `
            <form id="alumni-card-form" class="alumni-card-fields">
                ${input('Full name', 'name', 'text', '', true, 'alumni-name')}
                ${input('Student ID', 'id', 'text', '', true, 'alumni-id')}
                ${input('Department', 'department', 'text', '', true, 'alumni-department')}
                <datalist id="alumni-departments">${departments}</datalist>
                <div class="field">
                    <label for="alumni-photo">Photo</label>
                    <input id="alumni-photo" name="photo" type="file" accept="image/jpeg,image/png,image/webp"
                           aria-describedby="alumni-photo-help alumni-photo-status" required>
                    <p class="muted alumni-photo-help" id="alumni-photo-help">JPG, PNG or WebP up to 10 MB.</p>
                    <p class="alumni-photo-status" id="alumni-photo-status" role="status"></p>
                </div>
                <div class="actions"><button type="submit" class="btn" disabled>Download PNG</button></div>
            </form>`;
        content.innerHTML = '<div class="alumni-card-layout">' + panel('Card details', body(form)) +
            panel('Card preview', '<div class="alumni-card-preview">' +
                '<canvas width="638" height="1012" role="img" aria-label="Alumni card preview"></canvas></div>') +
            '</div>';

        const details = $('#alumni-card-form', content);
        const name = $('#alumni-name', details);
        const id = $('#alumni-id', details);
        const department = $('#alumni-department', details);
        const photoInput = $('#alumni-photo', details);
        const photoStatus = $('#alumni-photo-status', details);
        const download = $('button[type=submit]', details);
        const card = new AlumniCard($('canvas', content), logo);
        name.maxLength = 120;
        id.maxLength = 60;
        department.maxLength = 120;
        department.setAttribute('list', 'alumni-departments');

        let photo;
        const values = () => ({ name: name.value.trim(), id: id.value.trim(), department: department.value.trim() });
        const update = () => {
            const data = values();
            card.render(data, photo);
            download.disabled = !photo || Object.values(data).some(value => !value);
        };
        details.addEventListener('input', update, { signal });
        photoInput.addEventListener('change', async () => {
            const file = photoInput.files[0];
            photo?.close();
            photo = undefined;
            photoStatus.textContent = '';
            update();
            if (!file) return;

            try {
                if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 10 * 1024 * 1024) {
                    throw new Error('Choose a JPG, PNG or WebP photo up to 10 MB.');
                }
                const bitmap = await createImageBitmap(file);
                if (signal.aborted || photoInput.files[0] !== file) {
                    bitmap.close();
                    return;
                }
                photo = bitmap;
                update();
            } catch (error) {
                if (signal.aborted || photoInput.files[0] !== file) return;
                photoStatus.textContent = error instanceof DOMException ? 'This photo could not be opened.' : error.message;
                photoInput.value = '';
            }
        }, { signal });
        details.addEventListener('submit', event => {
            event.preventDefault();
            if (!download.disabled) card.download(values().id);
        }, { signal });
        signal.addEventListener('abort', () => photo?.close(), { once: true });
        update();
    }
}
