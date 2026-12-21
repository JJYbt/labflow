import { admin, profileRole, staff, state } from '../state.js';
import { esc } from '../utils/escape.js';
import { icon } from './icon.js';

export const navs = [
    ['overview', 'grid', '工作台'],
    ['devices', 'box', '设备资源'],
    ['reservations', 'calendar', '预约管理'],
    ['loans', 'exchange', '借还记录'],
    ['maintenance', 'tool', '维修管理'],
    ['stats', 'chart', '数据统计'],
    ['users', 'users', '用户与权限'],
];

export function shell(app, go) {
    app.innerHTML = `<div class="layout"><aside class="sidebar"><div class="brand"><div class="brand-mark">${icon(
        'flask'
    )}</div><div><div class="brand-name">Lab<span>Flow</span></div><div class="brand-sub">实验室管理平台</div></div></div><div class="nav-caption">工作空间 · WORKSPACE</div><nav class="nav" aria-label="主导航">${navs
        .filter((x) => x[0] !== 'devices' || !staff() || admin())
        .filter((x) => x[0] !== 'users' || admin())
        .filter((x) => x[0] !== 'stats' || staff())
        .map(
            ([id, ic, name], i) =>
                `${
                    id === 'stats'
                        ? '<div class="nav-divider"></div><div class="nav-caption">管理与洞察</div>'
                        : ''
                }<button class="nav-item ${
                    id === state.route ? 'active' : ''
                }" data-nav="${id}">${icon(ic)}<span>${name}</span>${
                    id === 'reservations' && state.dashboard.pendingReservations
                        ? `<span class="nav-count">${state.dashboard.pendingReservations}</span>`
                        : ''
                }</button>`
        )
        .join(
            ''
        )}</nav><div class="sidebar-bottom"><div class="help-card"><h4>使用帮助</h4><p></p><button class="text-btn" data-action="guide">查看借用指南 ${icon(
        'arrow'
    )}</button></div><div class="sidebar-footer">LABFLOW &nbsp; / &nbsp; CAMPUS EDITION</div></div></aside><div class="main-shell"><header class="topbar"><button class="icon-button mobile-toggle" data-action="menu" aria-label="打开导航">${icon(
        'menu'
    )}</button><div class="breadcrumb"><span>工作空间</span><span class="slash">/</span><strong id="breadcrumb-current">设备资源</strong></div><div class="top-tools"><label class="top-search">${icon(
        'search'
    )}<input id="global-search" placeholder="搜索设备名称、型号…" value="${esc(
        state.search
    )}" aria-label="搜索设备"><span class="keycap">/</span></label><button class="icon-button" data-action="notifications" aria-label="查看最新动态">${icon(
        'bell'
    )}<span class="bell-dot"></span></button><div class="vertical-line"></div><button class="profile" data-action="account" aria-label="账号与角色"><span class="avatar">${esc(
        state.user.name[0]
    )}</span><span class="profile-text"><strong>${esc(
        state.user.name
    )}</strong><small>${profileRole()}</small></span>${icon(
        'down'
    )}</button></div></header><main class="content"><div id="page"></div><footer class="page-footer"><span>${icon(
        'shield'
    )}实验室设备管理</span><span>${
        state.meta.demo ? '课程演示环境 · ' : ''
    }LabFlow © ${new Date().getFullYear()}</span></footer></main></div></div>`;
    const search = document.querySelector('#global-search');
    if(staff()&&!admin()){
        search.parentElement.remove();
        return;
    }
    let timer;
    search.oninput = () => {
        clearTimeout(timer);
        timer = setTimeout(() => {
            state.search = search.value;
            state.page = 0;
            go('devices');
        }, 300);
    };
}
