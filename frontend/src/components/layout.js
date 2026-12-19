import { admin, profileRole, state } from '../state.js';
import { esc } from '../utils/escape.js';
import { icon } from './icon.js';

export const navs = [
    ['devices', 'box', '设备资源'],
    ['reservations', 'calendar', '预约管理'],
    ['loans', 'exchange', '借还记录'],
    ['users', 'users', '用户与权限'],
];

export function shell(app, go) {
    app.innerHTML = `<div class="layout"><aside class="sidebar"><div class="brand"><div class="brand-mark">${icon(
        'flask'
    )}</div><div><div class="brand-name">Lab<span>Flow</span></div><div class="brand-sub">让实验，自由发生</div></div></div><div class="nav-caption">工作空间 · WORKSPACE</div><nav class="nav" aria-label="主导航">${navs
        .filter((x) => x[0] !== 'users' || admin())
        .map(([id, ic, name]) =>
            `<button class="nav-item ${id === state.route ? 'active' : ''}" data-nav="${id}">${icon(ic)}<span>${name}</span></button>`
        )
        .join(
            ''
        )}</nav><div class="sidebar-bottom"><div class="help-card"><h4>每次探索，都有支持</h4><p>了解设备借用流程，让实验准备更轻松。</p><button class="text-btn" data-action="guide">查看借用指南 ${icon(
        'arrow'
    )}</button></div><div class="sidebar-footer">LABFLOW &nbsp; / &nbsp; CAMPUS EDITION</div></div></aside><div class="main-shell"><header class="topbar"><button class="icon-button mobile-toggle" data-action="menu" aria-label="打开导航">${icon(
        'menu'
    )}</button><div class="breadcrumb"><span>工作空间</span><span class="slash">/</span><strong id="breadcrumb-current">设备资源</strong></div><div class="top-tools"><label class="top-search">${icon(
        'search'
    )}<input id="global-search" placeholder="搜索设备名称、型号…" value="${esc(
        state.search
    )}" aria-label="搜索设备"><span class="keycap">/</span></label><div class="vertical-line"></div><button class="profile" data-action="account" aria-label="账号与角色"><span class="avatar">${esc(
        state.user.name[0]
    )}</span><span class="profile-text"><strong>${esc(
        state.user.name
    )}</strong><small>${profileRole()}</small></span>${icon(
        'down'
    )}</button></div></header><main class="content"><div id="page"></div><footer class="page-footer"><span>${icon(
        'shield'
    )}共享设备 · 高效协作 · 让每一份灵感落地</span><span>${
        state.meta.demo ? '课程演示环境 · ' : ''
    }LabFlow © ${new Date().getFullYear()}</span></footer></main></div></div>`;
    const search = document.querySelector('#global-search');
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
