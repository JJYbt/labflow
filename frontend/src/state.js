export const state = {
    route: 'devices',
    user: null,
    refs: null,
    dashboard: null,
    page: 0,
    category: 0,
    search: '',
    status: 'ALL',
    resStatus: 'ALL',
    resPage: 0,
    loanPage: 0,
    loanScope: 'ALL',
    view: 'grid',
    epoch: 0,
    lastDevices: [],
    lastReservations: [],
    loans: [],
    maintenance: [],
    stats: null,
    users: [],
    token: sessionStorage.getItem('labflow-token') || '',
};

export const staff = () => state.user?.roles.some((r) => r === 'ADMIN' || r === 'MANAGER');
export const admin = () => state.user?.roles.includes('ADMIN');
export const profileRole = () => (admin() ? '系统管理员' : staff() ? '实验室管理员' : '学生');
