import { syncNotices, markRead } from './pages/overview/components/activity-list.js';
import { changeDue } from './pages/loans/components/due-dialog.js';
import { loansPage } from './pages/loans/components/loan-list.js';
import { api } from './services/api.js';
import { account, logout, restoreSession, showLogin } from './pages/auth/index.js';
import { admin, staff, state } from './state.js';
import { detail, editDevice, loadUnits, loadDevices, queryLabDevices, toggleFavorite } from './pages/devices/index.js';
import { navs, shell } from './components/layout.js';
import { addCatalogEntry } from './pages/overview/components/catalog.js';
import { labInventory } from './pages/devices/components/lab-inventory.js';
import { loadLoans, returnLoan, queryLoans, renderLoans } from './pages/loans/index.js';
import {
    addMaintenance,
    loadMaintenance,
    maintenanceAction,
    showReport,
} from './pages/maintenance/index.js';
import { loadOverview, showNotifications } from './pages/overview/index.js';
import { overviewPage } from './pages/overview/components/dashboard.js';
import {
    downloadReservations,
    guide,
    loadReservations,
    queryReservations,
    renderReservations,
    reservationAction,
    reserve,
} from './pages/reservations/index.js';
import { downloadStatistics, loadStatistics } from './pages/statistics/index.js';
import { dialog } from './components/dialog.js';
import { empty } from './components/page.js';
import { esc } from './utils/escape.js';
import { toast } from './components/toast.js';
import { createUserModal, loadUsers, roleModal } from './pages/users/index.js';

const app = document.querySelector('#app');
const pageLoaders = new Map([
    ['devices', loadDevices], ['units', loadUnits],
    ['overview', loadOverview],
    ['reservations', loadReservations],
    ['loans', loadLoans],
    ['maintenance', loadMaintenance],
    ['stats', loadStatistics],
    ['users', loadUsers],
]);

let lastPageHtml = '';
async function go(route) {
    if ((route === 'users' && !admin()) || (route === 'stats' && !staff())) {
        route = 'devices';
    }
    if (route === 'units' && staff() && !admin()) route='devices';
    state.route = route;
    const epoch = ++state.epoch;
    document.querySelectorAll('[data-nav]').forEach((button) => {
        button.classList.toggle('active', button.dataset.nav === (route==='units'?'devices':route));
    });
    document.querySelector('.sidebar')?.classList.remove('mobile-open');
    document.querySelector('#breadcrumb-current').textContent =
        navs.find((entry) => entry[0] === route)?.[2] || '设备资源';
    const page = document.querySelector('#page');
    page.innerHTML = '<div class="loading"><span class="loader"></span> 正在加载…</div>';
    try {
        const html = (await pageLoaders.get(route)?.()) ?? '';
        if (epoch === state.epoch) {
            lastPageHtml = html;
            page.innerHTML = `<div class="page">${html}</div>`;
            syncNotices();
        }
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
    state.dashboard = await api('/dashboard');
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
    Object.assign(state,{route:'overview',loanTab:0,loanScope:'ALL',loanPage:0,newLabId:null,newCategoryId:null,resPage:0,resStatus:'ALL',page:0,category:0,search:'',status:'ALL',month:null});
    [state.refs, state.dashboard] = await Promise.all([api('/references'), api('/dashboard')]);
    shell(app, go);
    await go(state.route);
}

document.addEventListener('click', async (event) => {
    const row=event.target.closest('[data-record]');
    if(row) markRead(row.dataset.record);
    const nav = event.target.closest('[data-nav]');
    if (nav) {
        if (dialog.open) dialog.close();
        if (admin() && nav.dataset.nav === 'loans') Object.assign(state, {loanPage:0, loanScope:'ALL'});
        if (admin() && nav.dataset.nav === 'reservations') Object.assign(state, {resPage:0, resStatus:'ALL'});
        await go(nav.dataset.nav);
        return;
    }

    const button = event.target.closest('[data-action]');
    if (!button || button.disabled) return;
    const { action, kind, operation } = button.dataset;
    const id = Number(button.dataset.id);
    try {
        switch (action) {
            case 'read':
                markRead(button.dataset.key);
                break;
            case 'add-lab':
            case 'add-category':
                addCatalogEntry(action === 'add-lab', refresh);
                break;
            case 'loan-scope':
                state.loanScope = button.dataset.scope;
                state.loanPage = 0;
                await go('loans');
                break;
            case 'loan-tab':
                state.loanTab=id;
                lastPageHtml = loansPage();
                document.querySelector('#page .page').innerHTML=lastPageHtml;
                break;
            case 'units':
                state.unitFilter=button.dataset.filter||state.lastDevices.find(d=>d.id===id).units.map(u=>u.id);
                await go('units');
                break;
            case 'month':
                state.month=button.dataset.month;
                await go('stats');
                break;
            case 'reschedule':
                await reserve(Number(button.dataset.device), refresh, id);
                break;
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
            case 'category':
                state.category = id;
                state.page = 0;
                await go('devices');
                break;
            case 'page':
                if (kind === 'devices') state.page = Number(button.dataset.page);
                else if (kind === 'loans') state.loanPage = Number(button.dataset.page);
                else state.resPage = Number(button.dataset.page);
                await go(kind);
                break;
            case 'view':
                state.view = button.dataset.view;
                await go('devices');
                break;
            case 'clear-search':
                state.search = '';
                state.page = 0;
                document.querySelector('#global-search').value = '';
                await go('devices');
                break;
            case 'res-status':
                state.resStatus = button.dataset.status;
                state.resPage = 0;
                await go('reservations');
                break;
            case 'favorite':
                toggleFavorite(id, button);
                break;
            case 'detail':
                await detail(id);
                break;
            case 'reserve':
                await reserve(id, refresh);
                break;
            case 'add-device':
                await editDevice(undefined, refresh);
                break;
            case 'edit-device':
                await editDevice(id, refresh);
                break;
            case 'reservation-action':
                reservationAction(id, operation, refresh);
                break;
            case 'due':
                changeDue(id, refresh);
                break;
            case 'return-loan':
                returnLoan(id, refresh);
                break;
            case 'add-maintenance':
                await addMaintenance(refresh);
                break;
            case 'maintenance-action':
                maintenanceAction(id, operation, refresh);
                break;
            case 'add-user':
                createUserModal(refresh);
                break;
            case 'roles':
                roleModal(id, refresh);
                break;
            case 'report':
                await showReport(button.dataset.id);
                break;
            case 'notifications':
                await updateInbox();
                showNotifications();
                break;
            case 'logout':
                await logout(app, loadWorkspace);
                break;
            case 'export-reservations':
                downloadReservations();
                break;
            case 'export-stats':
                downloadStatistics();
                break;
        }
    } catch (error) {
        toast(error.message, true);
        button.disabled = false;
    }
});

document.addEventListener('change', (event) => {
    if (event.target.id === 'reservation-status') {
        state.resStatus = event.target.value;
        state.resPage = 0;
        go('reservations');
    }
    if (event.target.id === 'device-status') {
        state.status = event.target.value;
        state.page = 0;
        go('devices');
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

let syncing = false;
async function syncWorkspace() {
    const {token, epoch, route} = state;
    const page = document.querySelector('#page .page');
    if (!token || !page || syncing || document.hidden || dialog.open) return;
    syncing = true;
    try {
        const [dashboard, records] = await Promise.all([
            api('/dashboard'),
            route === 'loans' ? queryLoans() : route === 'reservations' ? queryReservations() :
                route === 'devices' && staff() && !admin() ? queryLabDevices() : null,
        ]);
        // 切换账号、页面或弹出表单后，不再应用上一次请求的结果。
        if (token !== state.token || epoch !== state.epoch || !page.isConnected || dialog.open) return;
        state.dashboard = dashboard;
        const count = document.querySelector('.nav-count');
        if (count) {
            count.textContent = dashboard.pendingReservations;
            count.classList.toggle('hidden', !dashboard.pendingReservations);
        }
        let html;
        if (route === 'overview') html = overviewPage();
        if (route === 'loans') html = renderLoans(records);
        if (route === 'devices' && records) html = labInventory(records);
        if (route === 'reservations') html = renderReservations(records);
        if (html !== undefined && html !== lastPageHtml) {
            page.innerHTML = html;
            lastPageHtml = html;
        }
        syncNotices();
    } finally {
        syncing = false;
    }
}
const syncVisible = () => syncWorkspace().catch(() => {});
setInterval(syncVisible, 8000);
window.addEventListener('focus', syncVisible);
document.addEventListener('visibilitychange', syncVisible);
boot();
