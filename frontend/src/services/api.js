import { state } from '../state.js';

const localDev = ['localhost', '127.0.0.1'].includes(location.hostname) && location.port === '5173';
const backend = window.LABFLOW_API ?? (localDev ? 'http://127.0.0.1:8081' : '');

export function imageUrl(path) {
    return path?.startsWith('/uploads/') ? backend + path : path;
}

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
    let data;
    const signal = options.signal ?? (body == null || path.startsWith('/auth/')
        ? AbortSignal.timeout(15000) : undefined);
    try {
        response = await fetch(backend + '/api' + path, {
            ...options,
            headers,
            body,
            signal,
        });
        data = await response.json();
    } catch {
        if (signal?.aborted) throw new Error('请求超时，请检查后端服务和数据库连接后重试');
        if (response) throw new Error('服务返回了无法识别的响应');
        throw new Error('无法连接服务，请确认 Java 后端已启动');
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
