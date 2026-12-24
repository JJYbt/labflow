import { api } from '../../../services/api.js';
import { state } from '../../../state.js';
import { icon } from '../../../components/icon.js';
import { showRegistration } from './register-form.js';

export function showLogin(app, loadWorkspace) {
    app.innerHTML = `<main class="auth-stage">
        <div class="auth-art" aria-hidden="true"></div>
        <header class="auth-brand">
            <div class="brand-mark">${icon('flask')}</div>
            <div>Lab<span>Flow</span></div>
        </header>
        <section class="auth-panel" aria-labelledby="login-title">
            <h1 id="login-title">欢迎回来</h1>
            <p>登录实验室设备共享平台</p>
            <form id="login-form">
                <div class="field">
                    <label for="username">账号</label>
                    <input id="username" name="username" required autocomplete="username" placeholder="请输入账号">
                </div>
                <div class="field">
                    <label for="password">密码</label>
                    <input id="password" name="password" type="password" required autocomplete="current-password" placeholder="请输入密码">
                </div>
                <button class="btn btn-primary" type="submit">登录工作空间 ${icon('arrow')}</button>
                <div id="login-error" role="alert" class="inline-error hidden"></div>
            </form>
            <div class="auth-switch">还没有账号？<button type="button" class="text-btn" id="open-register">注册学生账号</button></div>
        </section>
    </main>`;
    app.querySelector('#open-register').onclick = () => showRegistration(app, username => {
        showLogin(app, loadWorkspace);
        if (username) {
            app.querySelector('#username').value = username;
            app.querySelector('.auth-panel p').textContent = '注册成功，请输入密码登录';
            app.querySelector('#password').focus();
        }
    });
    document.querySelector('#login-form').onsubmit = async (e) => {
        e.preventDefault();
        const btn = e.target.querySelector('button');
        btn.disabled = true;
        try {
            const fd = new FormData(e.target),
                result = await api('/auth/login', {
                    method: 'POST',
                    body: { username: fd.get('username').trim(), password: fd.get('password') },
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
}
