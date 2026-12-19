import { api } from '../services/api.js';
import { roleNames } from '../constants/labels.js';
import { state } from '../state.js';
import { esc } from '../utils/escape.js';
import { formModal } from '../components/dialog.js';
import { icon } from '../components/icon.js';
import { intro } from '../components/page.js';
import { toast } from '../components/toast.js';

function usersPage() {
    return (
        intro(
            '合适的权限，让协作更有序。',
            '管理成员角色和实验室归属，支持一位成员拥有多个角色。',
            'PEOPLE & PERMISSIONS'
        ) +
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">成员与角色 <span class="sub-count">${
            state.users.length
        } 位成员</span></h2><button class="btn btn-primary" data-action="add-user">${icon(
            'plus'
        )}新建成员</button></div><div class="table-wrap"><table><thead><tr><th>成员</th><th>账号</th><th>角色</th><th>管理实验室</th><th>操作</th></tr></thead><tbody>${state.users
            .map(
                (u) =>
                    `<tr><td><div class="table-device"><span class="avatar">${esc(
                        u.name[0]
                    )}</span><strong>${esc(u.name)}</strong></div></td><td>${esc(
                        u.username
                    )}</td><td>${u.roles
                        .map((r) => `<span class="tag">${roleNames[r]}</span>`)
                        .join('')}</td><td>${esc(
                        u.lab_name || '—'
                    )}</td><td><button class="btn btn-secondary btn-small" data-action="roles" data-id="${
                        u.id
                    }">${icon('edit')}调整角色</button></td></tr>`
            )
            .join(
                ''
            )}</tbody></table></div><div class="note">实验室管理员仅能处理所属实验室的设备与业务。权限会在服务端校验，并在下一次请求时生效。</div></section>`
    );
}

function userRoleFields(roles, labId) {
    const roleOptions = Object.entries(roleNames)
        .map(
            ([role, label]) =>
                `<label class="checkbox-row"><input type="checkbox" name="roles" value="${role}" ${
                    roles.includes(role) ? 'checked' : ''
                }>${label}</label>`
        )
        .join('');
    const labOptions = state.refs.labs
        .map(
            (lab) =>
                `<option value="${lab.id}" ${lab.id === labId ? 'selected' : ''}>${esc(
                    lab.name
                )}</option>`
        )
        .join('');
    return `<div class="field"><span>角色（可多选）</span>${roleOptions}</div>
    <div class="field"><label for="managed-lab">管理实验室（实验室管理员必选）</label><select id="managed-lab" name="labId"><option value="">不指定</option>${labOptions}</select></div>`;
}

function readUserRoles(formData) {
    const labId = formData.get('labId');
    return { roles: formData.getAll('roles'), labId: labId ? Number(labId) : null };
}

export async function loadUsers() {
    state.users = await api('/users');
    return usersPage();
}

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
