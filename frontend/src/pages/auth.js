import { api } from '../services/api.js';
import { state, profileRole } from '../state.js';
import { dialog, modal } from '../components/dialog.js';
import { icon } from '../components/icon.js';
import { toast } from '../components/toast.js';

export function account() {
    modal(
        '账号与角色',
        `${state.user.name} · ${profileRole()}`,
        `${
            state.meta.demo
                ? `<div class="note">选择体验身份，查看不同角色的操作范围。演示数据会保留。</div>${[
                      ['student', '学生', '预约设备、查看自己的预约与借用'],
                      ['manager', '实验室管理员', '管理电子创新实验室的设备和预约'],
                      ['admin', '系统管理员', '管理全部实验室与用户角色'],
                  ]
                      .map(
                          ([u, n, desc]) =>
                              `<button class="account-option" data-action="switch-user" data-username="${u}"><span class="avatar">${
                                  n[0]
                              }</span><span><strong>${n}</strong><small>${desc}</small></span>${icon(
                                  'arrow'
                              )}</button>`
                      )
                      .join('')}`
                : '<div class="note">当前身份权限已生效。</div>'
        }`,
        `<button class="btn btn-secondary" data-action="logout">${icon('logout')}退出登录</button>`
    );
}

export async function demoLogin(username = 'admin') {
    const result = await api('/auth/demo', { method: 'POST', body: { username } });
    state.token = result.token;
    state.user = result.user;
    sessionStorage.setItem('labflow-token', result.token);
}

export function showLogin(app, loadWorkspace) {
    app.innerHTML = `<div class="login"><div class="brand"><div class="brand-mark">${icon(
        'flask'
    )}</div><div class="brand-name">Lab<span>Flow</span></div></div><h2>欢迎回到实验室</h2><form id="login-form"><div class="field"><label for="username">账号</label><input id="username" name="username" required autocomplete="username" placeholder="请输入账号"></div><div class="field"><label for="password">密码</label><input id="password" name="password" type="password" required autocomplete="current-password" placeholder="请输入密码"></div><button class="btn btn-primary" type="submit">登录工作空间 ${icon(
        'arrow'
    )}</button><div id="login-error" class="inline-error hidden"></div></form>${
        state.meta.demo
            ? '<div class="note">体验账号：admin / manager / student<br>统一体验密码：Labflow123!</div><button class="btn btn-secondary" id="demo-login">直接进入演示</button>'
            : ''
    }</div>`;
    document.querySelector('#login-form').onsubmit = async (e) => {
        e.preventDefault();
        const btn = e.target.querySelector('button');
        btn.disabled = true;
        try {
            const fd = new FormData(e.target),
                result = await api('/auth/login', {
                    method: 'POST',
                    body: { username: fd.get('username'), password: fd.get('password') },
                });
            state.token = result.token;
            state.user = result.user;
            sessionStorage.setItem('labflow-token', result.token);
            await loadWorkspace();
        } catch (err) {
            const el = document.querySelector('#login-error');
            el.textContent = err.message;
            el.classList.remove('hidden');
        } finally {
            btn.disabled = false;
        }
    };
    document.querySelector('#demo-login')?.addEventListener('click', async () => {
        try {
            await demoLogin();
            await loadWorkspace();
        } catch (e) {
            toast(e.message, true);
        }
    });
}

export async function restoreSession() {
    if (!state.token) return;
    try {
        state.user = await api('/me');
    } catch {
        state.token = '';
        state.user = null;
    }
}

export async function logout(app, loadWorkspace) {
    await api('/auth/logout', { method: 'POST' });
    state.token = '';
    state.user = null;
    sessionStorage.removeItem('labflow-token');
    dialog.close();
    showLogin(app, loadWorkspace);
}
