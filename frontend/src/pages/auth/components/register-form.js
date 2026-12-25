import { api } from '../../../services/api.js';
import { icon } from '../../../components/icon.js';

export function showRegistration(app, backToLogin) {
    const panel = app.querySelector('.auth-panel');
    panel.classList.add('register-panel');
    panel.innerHTML = `
        <h1 id="login-title">注册学生账号</h1>
        <p>请填写真实姓名，方便老师核对借还记录</p>
        <form id="register-form">
            <div class="field"><label for="username">账号</label>
                <input id="username" name="username" autocomplete="username" required maxlength="40" placeholder="请输入登录账号"></div>
            <div class="field"><label for="name">姓名</label>
                <input id="name" name="name" autocomplete="name" required maxlength="50" placeholder="请输入姓名"></div>
            <div class="field"><label for="password">密码</label>
                <input id="password" name="password" type="password" autocomplete="new-password" required minlength="8" maxlength="72" placeholder="至少 8 个字符"></div>
            <div class="field"><label for="confirm">确认密码</label>
                <input id="confirm" name="confirm" type="password" autocomplete="new-password" required placeholder="再次输入密码"></div>
            <button class="btn btn-primary" type="submit">注册 ${icon('arrow')}</button>
            <div id="register-error" role="alert" class="inline-error hidden"></div>
        </form>
        <div class="auth-switch">已有账号？<button class="text-btn" type="button" id="back-login">返回登录</button></div>`;
    const back = panel.querySelector('#back-login');
    back.onclick = () => backToLogin();
    panel.querySelector('#username').focus();
    panel.querySelector('#register-form').onsubmit = async event => {
        event.preventDefault();
        const form = event.currentTarget;
        const submit = form.querySelector('button');
        const error = form.querySelector('#register-error');
        const fields = new FormData(form);
        const username = fields.get('username').trim();
        const name = fields.get('name').trim();
        const password = fields.get('password');
        error.classList.add('hidden');
        try {
            if (!username || !name || !password.trim()) throw new Error('账号、姓名和密码不能只包含空格');
            if (password !== fields.get('confirm')) throw new Error('两次输入的密码不一致');
            submit.disabled = back.disabled = true;
            const user = await api('/auth/register', { method: 'POST', body: { username, name, password } });
            backToLogin(user.username);
        } catch (err) {
            error.textContent = err.message;
            error.classList.remove('hidden');
        } finally {
            submit.disabled = back.disabled = false;
        }
    };
}
