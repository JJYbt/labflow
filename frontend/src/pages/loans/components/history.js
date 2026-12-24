import { state } from '../../../state.js';
import { badge } from '../../../components/badge.js';
import { pages } from '../../../components/page.js';
import { esc } from '../../../utils/escape.js';
import { overdue } from '../return-policy.js';

function time(value) {
    return value ? esc(value.slice(0,16).replace('T',' ')) : '—';
}

export function loanHistory(data) {
    const scope = state.loanScope;
    const title = {ALL:'借还记录', OVERDUE:'逾期未还', CURRENT:'当前借用'}[scope];
    const rows = data.items.map(l => `<tr>
        <td><strong>${esc(l.device_name)}</strong><small>${esc(l.device_code)} · #${l.reservation_id}</small></td>
        <td>${esc(l.lab_name)}</td><td>${esc(l.user_name)}</td>
        <td>${time(l.borrowed_at)}</td><td>${time(l.due_at)}</td><td>${time(l.returned_at)}</td>
        <td>${badge(l.returned_at ? 'RETURNED' : overdue(l) ? 'OVERDUE' : 'BORROWED')}</td>
        </tr>`).join('');
    return `<section class="workspace"><div class="workspace-title record-heading">
        <h2 class="section-title">${title}<span class="sub-count">全部实验室 · ${data.total} 条</span></h2>
        ${scope==='ALL' ? '' : '<button class="text-btn" data-nav="loans">查看全部借还记录 →</button>'}</div>
        <div class="table-wrap"><table class="record-table"><thead><tr>
        <th>设备 / 预约编号</th><th>所属实验室</th><th>借用人</th><th>实际借出</th>
        <th>应还时间</th><th>实际归还</th><th>状态</th></tr></thead>
        <tbody>${rows || '<tr><td colspan="7">暂无记录</td></tr>'}</tbody></table></div>
        ${pages(data.total,data.page,data.size,'loans')}</section>`;
}
