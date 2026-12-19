import { state } from '../state.js';

export async function api(path, options = {}) {
    const headers = {
        ...(state.token ? { Authorization: 'Bearer ' + state.token } : {}),
        ...options.headers,
    };
    let body = options.body;
    if (body && !(body instanceof FormData)) {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(body);
    }
    let response;
    try {
        response = await fetch((window.LABFLOW_API || '') + '/api' + path, {
            ...options,
            headers,
            body,
        });
    } catch {
        throw new Error('无法连接服务，请确认 Java 后端已启动');
    }
    let data;
    try {
        data = await response.json();
    } catch {
        throw new Error('服务返回了无法识别的响应');
    }
    if (!response.ok) {
        if (response.status === 401) {
            state.token = '';
            sessionStorage.removeItem('labflow-token');
        }
        throw new Error(data.message || '操作未完成，请重试');
    }
    return data;
}
