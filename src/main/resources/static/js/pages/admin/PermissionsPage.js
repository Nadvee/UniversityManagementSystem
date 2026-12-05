import { AdminPage } from '../../core/AdminPage.js';

export class PermissionsPage extends AdminPage {
    constructor() { super('permissions'); }

    async render() {
        const { content } = this.context;
        const { actions, api, badge, body, button, fmtDate, form, input, panel, post, select, table, toast } =
            this.ui.bindings(this.api);
        const load = this.watch(() => api('/admin/permissions'), ({ roles, history }) => {
            const options = roles.map(row => [row.permission_id, row.code + ' · ' + row.role]);
            const roleColumns = [
                ['Role', 'role'], ['Permission', 'code'], ['Features', 'description'],
                ['Status', row => badge(row.enabled ? 'Granted' : 'Revoked')],
                ['', row => button(row.enabled ? 'Revoke' : 'Grant', 'permission-role',
                    [row.role, row.permission_id, !row.enabled].join(':'), row.enabled ? 'danger' : 'light')]
            ];
            const historyColumns = [
                ['Account ID', 'login_id'], ['Permission', 'code'],
                ['Action', row => badge(row.allowed ? 'Granted' : 'Revoked')], ['Changed by', 'actor'],
                ['Changed at', row => fmtDate(row.granted_at)], ['Superseded at', row => fmtDate(row.revoked_at)]
            ];
            content.innerHTML = panel('Role permissions', table(roles, roleColumns)) +
                panel('Individual access', body(
                    '<form id="permission-form" class="form-grid">' +
                    input('Student or teacher ID', 'loginId') +
                    select('Permission', 'permissionId', options) +
                    select('Action', 'allowed', [['true', 'Grant'], ['false', 'Revoke']]) +
                    '<div><button type="submit" class="btn">Update permission</button></div></form>'
                ), 'An individual setting takes precedence over the role permission.') +
                panel('Individual grant and revoke history', table(history, historyColumns, 'No individual changes yet.'));

            form('#permission-form', async data => {
                const result = await post('/admin/permissions', {
                    loginId: data.loginId.trim(), permissionId: Number(data.permissionId), allowed: data.allowed === 'true'
                });
                await load();
                toast(result.message);
            });
        });
        actions(async (action, id) => {
            if (action !== 'permission-role') return;
            const [role, permissionId, allowed] = id.split(':');
            const result = await post('/admin/permissions', {
                role, permissionId: Number(permissionId), allowed: allowed === 'true'
            });
            await load();
            toast(result.message);
        });
        await load();
    }
}
