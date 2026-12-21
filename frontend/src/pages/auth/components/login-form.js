import { api } from '../../../services/api.js';
import { state } from '../../../state.js';
import { icon } from '../../../components/icon.js';
import { toast } from '../../../components/toast.js';
import { demoLogin } from '../session.js';

export function showLogin(app, loadWorkspace) {
    app.innerHTML = `<div class="login"><div class="brand"><div class="brand-mark">${icon(
        'flask'
    )}</div><div class="brand-name">Lab<span>Flow</span></div></div><h2>欢迎回到实验室</h2><form id="login-form"><div class="field"><label for="username">账号</label><input id="username" name="username" required autocomplete="username" placeholder="请输入账号"></div><div class="field"><label for="password">密码</label><input id="password" name="password" type="password" required autocomplete="current-password" placeholder="请输入密码"></div><button class="btn btn-primary" type="submit">登录工作空间 ${icon(
        'arrow'
    )}</button><div id="login-error" class="inline-error hidden"></div></form>${
        state.meta.demo
            ? '<div class="note">学生 student · 系统管理员 admin<br>实验室管理员 manager、manager2 至 manager5<br>显微镜审批使用 manager3<br>统一体验密码：Labflow123!</div><button class="btn btn-secondary" id="demo-login">直接进入演示</button>'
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
