export const state = {
    route: 'devices',
    user: null,
    refs: null,
    page: 0,
    search: '',
    resStatus: 'ALL',
    resPage: 0,
    epoch: 0,
    meta: null,
    lastReservations: [],
    loans: [],
    users: [],
    token: sessionStorage.getItem('labflow-token') || '',
};

export const staff = () => state.user?.roles.some((r) => r === 'ADMIN' || r === 'MANAGER');
export const admin = () => state.user?.roles.includes('ADMIN');
export const profileRole = () => (admin() ? '系统管理员' : staff() ? '实验室管理员' : '学生');
