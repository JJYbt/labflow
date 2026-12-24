import { api } from '../../services/api.js';
import { state } from '../../state.js';

export async function restoreSession() {
    if (!state.token) return;
    try {
        state.user = await api('/me');
    } catch (error) {
        // api 在 401 时清除令牌，临时断网或超时则保留会话并允许重试。
        if (state.token) throw error;
        state.user = null;
    }
}
