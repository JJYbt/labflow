import { recordKey, unread } from '../../overview/components/activity-list.js';
import { admin } from '../../../state.js';
import { imageUrl } from '../../../services/api.js';
import { staff, state } from '../../../state.js';
import { badge } from '../../../components/badge.js';
import { empty, pages } from '../../../components/page.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { icon } from '../../../components/icon.js';
import { requiresLabManager, reservationStatus } from '../../loans/return-policy.js';

function reservationButtons(r) {
    if (r.status === 'BORROWED' && requiresLabManager(r))
        return '<span class="return-hint">已逾期，待所属实验室管理员验收</span>';
    let buttons = [];
    const expired=Date.parse(r.start_at+'+08:00')<=Date.now();
    if (staff() && r.status === 'PENDING' && !expired)
        buttons = [
            ['approve', '通过', 'soft'],
            ['reject', '驳回', 'secondary'],
        ];
    else if (staff() && r.status === 'APPROVED') buttons = [['borrow', '登记借出', 'soft']];
    else if (staff() && r.status === 'BORROWED') buttons = [['return', '归还验收', 'soft']];
    if (
        ['PENDING', 'APPROVED', 'RESCHEDULE_REQUIRED'].includes(r.status) &&
        (staff() || r.user_id === state.user.id)
    )
        buttons.push(['cancel', '取消', 'secondary']);
    const hint=expired && r.status==='PENDING'?'<span class="tag">时段已过，请改约</span>':'';
    const change = !staff() && ['PENDING','APPROVED','RESCHEDULE_REQUIRED'].includes(r.status)
        ? `<button class="text-btn" data-action="reschedule" data-id="${r.id}" data-device="${r.device_id}">改约</button>` : '';
    return (
        hint + change + buttons
            .map(
                ([action, label, style]) =>
                    `<button class="btn btn-${style} btn-small" data-action="reservation-action" data-operation="${action}" data-id="${r.id}">${label}</button>`
            )
            .join('') || '<span>—</span>'
    );
}

const statusOptions = [
            ['ALL', '全部预约'],
            ['PENDING', '待审批'],
            ['REJECTED','已驳回'],['CANCELLED','已取消'],
            ['APPROVED', '待借出'],
            ['BORROWED', '借出中（含逾期）'],
            ['COMPLETED', '已完成'],
            ['RESCHEDULE_REQUIRED', '需要改约'],
        ];

function adminReservations(data) {
    const rows = data.items.map(r => `<tr ${unread(r) ? `data-record="${recordKey(r)}"` : ''}>
        <td><strong>${esc(r.device_name)}</strong><small>${esc(r.device_code)} · #${r.id}</small></td>
        <td>${esc(r.lab_name)}</td><td>${esc(r.user_name)}</td>
        <td class="date-cell">${esc(r.start_at.slice(0,16).replace('T',' '))}<br>至 ${esc(r.end_at.slice(0,16).replace('T',' '))}</td>
        <td title="${esc(r.purpose)}">${esc(r.purpose.length > 12 ? r.purpose.slice(0,12) + '…' : r.purpose)}</td>
        <td>${badge(reservationStatus(r))}</td>
        <td><div class="table-actions">${reservationButtons(r)}</div></td></tr>`).join('');
    return `<section class="workspace"><div class="workspace-title record-heading">
        <h2 class="section-title">预约管理<span class="sub-count">全部实验室 · ${data.total} 条</span></h2>
        <div class="filter-tools"><select class="select" id="reservation-status" aria-label="预约状态">
        ${statusOptions.map(([key,name]) => `<option value="${key}" ${state.resStatus===key?'selected':''}>${name}</option>`).join('')}
        </select><button class="btn btn-secondary" data-action="export-reservations">${icon('download')}导出本页</button></div></div>
        <div class="table-wrap"><table class="record-table"><thead><tr>
        <th>设备 / 预约编号</th><th>所属实验室</th><th>借用人</th><th>预约时段</th><th>用途</th><th>状态</th><th>操作</th>
        </tr></thead><tbody>${rows || '<tr><td colspan="7">暂无符合条件的预约</td></tr>'}</tbody></table></div>
        ${pages(data.total, state.resPage, 8, 'reservations')}</section>`;
}

export function reservationsPage(data) {
    if (admin()) return adminReservations(data);
    return (
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">${
            staff() ? '预约管理' : '我的预约'
        }<span class="sub-count">${
            data.total
        } 条记录</span></h2><button class="btn btn-secondary" data-action="export-reservations">${icon(
            'download'
        )}导出本页</button></div><div class="filter-bar"><div class="tabs">${statusOptions
            .map(
                ([s, n]) =>
                    `<button class="tab ${
                        state.resStatus === s ? 'active' : ''
                    }" data-action="res-status" data-status="${s}">${n}</button>`
            )
            .join('')}</div><button class="text-btn ${staff()&&!admin()?"hidden":""}" data-nav="devices">${icon(
            'plus'
        )}新建预约</button></div>${
            data.items.length
                ? `<div class="table-wrap"><table><thead><tr><th>设备 / 预约编号</th><th>借用人</th><th>预约时段</th><th>用途</th><th>状态</th><th>操作</th></tr></thead><tbody>${data.items
                      .map(
                          (r) =>
                              `<tr ${unread(r)?`data-record="${recordKey(r)}"`:""}><td><div class="table-device"><img src="${esc(
                                  imageUrl(r.image_url)
                              )}" alt=""><div><strong>${esc(
                                  r.device_name
                              )}</strong><small>${esc(r.device_code)} · ${esc(r.lab_name)} · LF-R${String(r.id).padStart(
                                  5,
                                  '0'
                              )}</small></div></div></td><td>${esc(
                                  r.user_name
                              )}</td><td class="date-cell">${fmt(r.start_at)}<br>至 ${fmt(
                                  r.end_at
                              )}</td><td title="${esc(r.purpose)}">${esc(
                                  r.purpose.length > 14 ? r.purpose.slice(0, 14) + '…' : r.purpose
                              )}</td><td>${badge(
                                  reservationStatus(r)
                              )}</td><td><div class="table-actions">${reservationButtons(
                                  r
                              )}</div></td></tr>`
                      )
                      .join('')}</tbody></table></div>`
                : empty('当前没有符合条件的预约', '提交新预约，或切换状态查看其他记录。')
        }${pages(data.total, state.resPage, 8, 'reservations')}</section>`
    );
}
