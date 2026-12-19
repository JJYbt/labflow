import { roleNames } from '../../../constants/labels.js';
import { state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { icon } from '../../../components/icon.js';


export function usersPage() {
    return (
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
