import { api } from '../../../services/api.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';
import { readUserRoles, userRoleFields } from './role-fields.js';

export function createUserModal(onSaved) {
    formModal(
        '新建成员',
        '',
        `<div class="field"><label for="new-user-name">姓名</label><input id="new-user-name" name="name" required maxlength="50" autocomplete="off"></div>
    <div class="field"><label for="new-username">账号</label><input id="new-username" name="username" required maxlength="40" autocomplete="off"></div>
    <div class="field"><label for="new-user-password">初始密码</label><input id="new-user-password" name="password" type="password" required minlength="8" maxlength="72" autocomplete="new-password" placeholder="至少 8 个字符"></div>
    ${userRoleFields(['STUDENT'], null)}`,
        '创建账号',
        async (formData) => {
            await api('/users', {
                method: 'POST',
                body: {
                    name: formData.get('name').trim(),
                    username: formData.get('username').trim(),
                    password: formData.get('password'),
                    ...readUserRoles(formData),
                },
            });
            toast('成员已创建，可以使用新账号登录');
        },
        onSaved
    );
}
