import { api } from '../../services/api.js';
import { state } from '../../state.js';

export async function demoLogin(username = 'admin') {
    const result = await api('/auth/demo', { method: 'POST', body: { username } });
    state.token = result.token;
    state.user = result.user;
    sessionStorage.setItem('labflow-token', result.token);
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
