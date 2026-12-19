import { recordKey, unread } from '../../overview/components/activity-list.js';
import { admin } from '../../../state.js';
import { imageUrl } from '../../../services/api.js';
import { staff, state } from '../../../state.js';
import { badge } from '../../../components/badge.js';
import { empty, pages } from '../../../components/page.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { icon } from '../../../components/icon.js';

function reservationButtons(r) {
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

export function reservationsPage(data) {
    return (
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">${
            staff() ? '预约管理' : '我的预约'
        }<span class="sub-count">${
            data.total
        } 条记录</span></h2><button class="btn btn-secondary" data-action="export-reservations">${icon(
            'download'
        )}导出本页</button></div><div class="filter-bar"><div class="tabs">${[
            ['ALL', '全部预约'],
            ['PENDING', '待审批'],
            ['REJECTED','已驳回'],['CANCELLED','已取消'],
            ['APPROVED', '待借出'],
            ['BORROWED', '使用中'],
            ['COMPLETED', '已完成'],
            ['RESCHEDULE_REQUIRED', '需要改约'],
        ]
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
                                  r.status
                              )}</td><td><div class="table-actions">${reservationButtons(
                                  r
                              )}</div></td></tr>`
                      )
                      .join('')}</tbody></table></div>`
                : empty('当前没有符合条件的预约', '提交新预约，或切换状态查看其他记录。')
        }${pages(data.total, state.resPage, 8, 'reservations')}</section>`
    );
}
