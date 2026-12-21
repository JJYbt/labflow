import { esc } from '../../../utils/escape.js';
import { profileRole, state } from '../../../state.js';
import { modal } from '../../../components/dialog.js';
import { icon } from '../../../components/icon.js';

export function account() {
    modal(
        '账号与角色',
        `${state.user.name} · ${profileRole()}`,
        `${
            state.meta.demo
                ? `<div class="note">选择体验身份，查看不同角色的操作范围。演示数据会保留。</div>${[
                      ['student', '学生', '预约设备、查看自己的预约与借用'],
                      ['manager', '实验室管理员', '管理电子创新实验室的设备和预约'],
                      ...state.refs.labs.filter(l=>[2,3,4,5].includes(l.id)).map(l=>['manager'+l.id,l.name,'实验室管理员 · manager'+l.id]),
                      ['admin', '系统管理员', '管理全部实验室与用户角色'],
                  ]
                      .map(
                          ([u, n, desc]) =>
                              `<button class="account-option" data-action="switch-user" data-username="${u}"><span class="avatar">${
                                  n[0]
                              }</span><span><strong>${esc(n)}</strong><small>${desc}</small></span>${icon(
                                  'arrow'
                              )}</button>`
                      )
                      .join('')}`
                : '<div class="note">当前身份权限已生效。</div>'
        }`,
        `<button class="btn btn-secondary" data-action="logout">${icon('logout')}退出登录</button>`
    );
}
