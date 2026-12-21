import { api } from '../../../services/api.js';
import { state } from '../../../state.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';
import { readUserRoles, userRoleFields } from './role-fields.js';

export function roleModal(id, onSaved) {
    const user = state.users.find((user) => user.id === id);
    formModal(
        '调整成员角色',
        user.name + ' · ' + user.username,
        userRoleFields(user.roles, user.managed_lab_id),
        '保存角色',
        async (formData) => {
            await api(`/users/${id}/roles`, { method: 'PUT', body: readUserRoles(formData) });
            state.user = await api('/me');
            toast('成员角色已更新');
        },
        onSaved
    );
}
