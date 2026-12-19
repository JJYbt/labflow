import { api } from './services/api.js';
import { account, demoLogin, logout, restoreSession, showLogin } from './pages/auth.js';
import { admin, profileRole, state } from './state.js';
import { loadBookingDevices } from './pages/booking-devices.js';
import { navs, shell } from './components/layout.js';
import { loadLoans, returnLoan } from './pages/loans.js';
import {
    downloadReservations,
    guide,
    loadReservations,
    reservationAction,
    reserve,
} from './pages/reservations.js';
import { dialog } from './components/dialog.js';
import { empty } from './components/page.js';
import { esc } from './utils/escape.js';
import { toast } from './components/toast.js';
import { createUserModal, loadUsers, roleModal } from './pages/users.js';

const app = document.querySelector('#app');
const pageLoaders = new Map([
    ['devices', loadBookingDevices],
    ['reservations', loadReservations],
    ['loans', loadLoans],
    ['users', loadUsers],
]);

async function go(route) {
    if (route === 'users' && !admin()) {
        route = 'devices';
    }
    state.route = route;
    const epoch = ++state.epoch;
    document.querySelectorAll('[data-nav]').forEach((button) => {
        button.classList.toggle('active', button.dataset.nav === route);
    });
    document.querySelector('.sidebar')?.classList.remove('mobile-open');
    document.querySelector('#breadcrumb-current').textContent =
        navs.find((entry) => entry[0] === route)?.[2] || '设备资源';
    const page = document.querySelector('#page');
    page.innerHTML = '<div class="loading"><span class="loader"></span> 正在加载…</div>';
    try {
        const html = (await pageLoaders.get(route)?.()) ?? '';
        if (epoch === state.epoch) page.innerHTML = `<div class="page">${html}</div>`;
    } catch (error) {
        if (epoch === state.epoch) {
            page.innerHTML = empty(
                '加载暂未完成',
                error.message,
                '<button class="btn btn-primary" data-action="retry">重新加载</button>'
            );
        }
    }
}

async function refresh() {
    const searchActive = document.activeElement?.id === 'global-search';
    shell(app, go);
    await go(state.route);
    if (searchActive) {
        const search = document.querySelector('#global-search');
        search.focus();
        search.setSelectionRange(search.value.length, search.value.length);
    }
}

async function loadWorkspace() {
    state.refs = await api('/references');
    shell(app, go);
    await go(state.route);
}

async function switchUser(button) {
    button.disabled = true;
    await demoLogin(button.dataset.username);
    dialog.close();
    state.route = 'devices';
    state.page = 0;
    state.resPage = 0;
    await loadWorkspace();
    toast('已切换为' + profileRole());
}

document.addEventListener('click', async (event) => {
    const nav = event.target.closest('[data-nav]');
    if (nav) {
        if (dialog.open) dialog.close();
        await go(nav.dataset.nav);
        return;
    }

    const button = event.target.closest('[data-action]');
    if (!button || button.disabled) return;
    const { action, kind, operation } = button.dataset;
    const id = Number(button.dataset.id);
    try {
        switch (action) {
            case 'close':
                dialog.close();
                break;
            case 'menu':
                document.querySelector('.sidebar').classList.toggle('mobile-open');
                break;
            case 'retry':
                await refresh();
                break;
            case 'guide':
                guide();
                break;
            case 'account':
                account();
                break;
            case 'page':
                if (kind === 'devices') state.page = Number(button.dataset.page);
                else state.resPage = Number(button.dataset.page);
                await go(kind);
                break;
            case 'res-status':
                state.resStatus = button.dataset.status;
                state.resPage = 0;
                await go('reservations');
                break;
            case 'reserve':
                await reserve(id, refresh);
                break;
            case 'reservation-action':
                reservationAction(id, operation, refresh);
                break;
            case 'return-loan':
                returnLoan(id, refresh);
                break;
            case 'add-user':
                createUserModal(refresh);
                break;
            case 'roles':
                roleModal(id, refresh);
                break;
            case 'switch-user':
                await switchUser(button);
                break;
            case 'logout':
                await logout(app, loadWorkspace);
                break;
            case 'export-reservations':
                downloadReservations();
                break;
        }
    } catch (error) {
        toast(error.message, true);
        button.disabled = false;
    }
});

document.addEventListener('keydown', (event) => {
    if (
        event.key === '/' &&
        !dialog.open &&
        !['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement.tagName)
    ) {
        event.preventDefault();
        document.querySelector('#global-search')?.focus();
    }
});

async function boot() {
    try {
        state.meta = await api('/meta');
        await restoreSession();
        if (state.user) await loadWorkspace();
        else showLogin(app, loadWorkspace);
    } catch (error) {
        app.innerHTML = `<div class="boot"><div class="boot-mark">L↗</div><h2>LabFlow</h2>
            <p>${esc(
                error.message
            )}</p><button class="btn btn-primary" id="retry-boot">重新连接</button></div>`;
        document.querySelector('#retry-boot').onclick = boot;
    }
}

boot();
