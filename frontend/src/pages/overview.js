import { api } from '../services/api.js';
import { state } from '../state.js';
import { badge } from '../components/badge.js';
import { empty, intro } from '../components/page.js';
import { esc } from '../utils/escape.js';
import { fmt } from '../utils/date.js';
import { icon } from '../components/icon.js';
import { modal } from '../components/dialog.js';

export function metrics() {
    const d = state.dashboard;
    return `<div class="metrics">${[
        ['全部设备', d.totalDevices, '台', 'box'],
        ['可预约设备', d.availableDevices, '台', 'check'],
        ['正在使用', d.totalDevices - d.availableDevices - d.maintenanceDevices, '台', 'clock'],
        ['维护中', d.maintenanceDevices, '台', 'tool'],
    ]
        .map(
            (x) =>
                `<div class="metric"><div><div class="metric-label">${
                    x[0]
                }</div><div class="metric-value">${x[1]}<small>${
                    x[2]
                }</small></div></div><div class="metric-icon">${icon(x[3])}</div></div>`
        )
        .join('')}</div>`;
}

function activityList() {
    return (
        state.dashboard.recentActivity
            .map(
                (a) =>
                    `<div class="activity"><div class="activity-dot">${icon(
                        a.kind === 'maintenance' ? 'tool' : 'calendar'
                    )}</div><div><strong>${esc(a.message)}</strong><p>${esc(a.actor_name)} · ${fmt(
                        a.created_at
                    )}</p></div></div>`
            )
            .join('') || empty('还没有新的动态', '完成一次预约，开启你的实验记录。')
    );
}

function overviewPage() {
    const hour = new Date().getHours(),
        hello = hour < 12 ? '上午好' : hour < 18 ? '下午好' : '晚上好';
    return (
        intro(
            `${hello}，${state.user.name}。`,
            '实验室的一切进展，在这里一目了然。',
            'YOUR LAB, IN FLOW'
        ) +
        `<section class="welcome"><div class="eyebrow">MAKE ROOM FOR YOUR NEXT IDEA</div><h2>让探索的脚步，更进一步。</h2><p>目前有 ${
            state.dashboard.availableDevices
        } 台设备可供预约。<br>从一个想法开始，让每次实验都有所发现。</p><button class="btn btn-primary" data-nav="devices">浏览设备 ${icon(
            'arrow'
        )}</button><img src="/assets/microscope.svg" alt="显微镜插画"></section>` +
        metrics() +
        `<div class="two-column"><section class="panel"><div class="panel-title"><h2 class="section-title">当前借用</h2><button class="text-btn" data-nav="loans">查看全部 ${icon(
            'arrow'
        )}</button></div>${
            state.dashboard.loans.length
                ? state.dashboard.loans
                      .map(
                          (l) =>
                              `<div class="activity"><div class="table-device"><img src="${esc(
                                  l.image_url
                              )}" alt=""><div><strong>${esc(l.device_name)}</strong><small>${esc(
                                  l.user_name
                              )} · ${fmt(
                                  l.due_at
                              )} 前归还</small></div></div><span style="margin-left:auto">${badge(
                                  'BORROWED'
                              )}</span></div>`
                      )
                      .join('')
                : empty('当前没有借用中的设备', '前往设备资源，开始一次新的预约。')
        }<div class="note">${icon(
            'info'
        )} 预约通过后，由实验室管理员办理借出和归还验收。</div></section><section class="panel"><div class="panel-title"><h2 class="section-title">最近动态</h2><span class="sub-count">实时更新</span></div>${activityList()}</section></div>`
    );
}

export async function loadOverview() {
    state.dashboard = await api('/dashboard');
    return overviewPage();
}

export function showNotifications() {
    modal(
        '最近动态',
        '实验室的最新进展',
        activityList(),
        '<button class="btn btn-primary" data-action="close">知道了</button>'
    );
}
