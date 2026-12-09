import { AuthenticatedPage } from '../core/AuthenticatedPage.js';

class ProfilePage extends AuthenticatedPage {
    #role;

    constructor(role) {
        super('profile');
        this.#role = role;
    }

    get requiredRole() { return this.#role; }

    async load() {
        this.context.profile = await this.api.request('/profile/me');
    }

    render() {
        const { content, profile, user } = this.context;
        const { $, api, body, esc, form, input, panel, select, toast } = this.ui.bindings(this.api);
        const fields = [
            ['Full name', 'fullName', 'text', profile.full_name, 120, 'name'],
            ['Mobile number', 'mobileNumber', 'tel', profile.mobile_number, 32, 'tel'],
            ['Email', 'email', 'email', profile.email, 254, 'email']
        ];
        if (this.requiredRole === 'STUDENT') {
            fields.push(["Father's name", 'fatherName', 'text', profile.father_name, 120, 'off'],
                ["Mother's name", 'motherName', 'text', profile.mother_name, 120, 'off']);
        }
        const address = (label, key, value) =>
            '<div class="field"><label for="' + key + '">' + label + '</label>' +
            '<textarea id="' + key + '" name="' + key + '" maxlength="500" rows="3">' + esc(value ?? '') + '</textarea></div>';
        const [fullName, mobileNumber, email, ...parents] = fields.map(([label, key, type, value]) =>
            input(label, key, type, value ?? '', key === 'fullName'));
        const bloodGroups = [['', 'Select blood group'],
            ...['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'].map(group => [group, group])];
        const bloodGroup = select('Blood group', 'bloodGroup', bloodGroups, profile.blood_group ?? '');
        content.innerHTML = panel('Personal details', body(
            '<form id="profile-form"><div class="form-grid two">' +
            fullName + mobileNumber + email + bloodGroup + parents.join('') +
            address('Permanent address', 'permanentAddress', profile.permanent_address) +
            address('Present address', 'presentAddress', profile.present_address) +
            '</div><div class="actions layout-7"><button type="submit" class="btn" data-pending-label="Saving…" data-success-label="Saved ✓" aria-live="polite">Save profile</button></div></form>'
        ), (this.requiredRole === 'STUDENT' ? 'Student ID' : 'Teacher ID') + ' · ' + profile.login_id);

        for (const [, key, , , limit, autocomplete] of fields) {
            const control = $('#' + key, content);
            control.maxLength = limit;
            control.autocomplete = autocomplete;
        }
        form('#profile-form', async data => {
            const updated = await api('/profile/me', { method: 'PUT', body: data });
            user.full_name = updated.full_name;
            $('.user-block strong').textContent = updated.full_name;
            $('.user-block .avatar').textContent = updated.full_name.slice(0, 1);
            toast('Profile saved.');
        });
    }
}

export class StudentProfilePage extends ProfilePage {
    constructor() { super('STUDENT'); }
}

export class TeacherProfilePage extends ProfilePage {
    constructor() { super('TEACHER'); }
}
