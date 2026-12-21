import { roleNames } from '../../../constants/labels.js';
import { state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';

export function userRoleFields(roles, labId) {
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

export function readUserRoles(formData) {
    const labId = formData.get('labId');
    return { roles: formData.getAll('roles'), labId: labId ? Number(labId) : null };
}
