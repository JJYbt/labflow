import { state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { pages } from '../../../components/page.js';
import { badge } from '../../../components/badge.js';
import { fmt } from '../../../utils/date.js';
import { overdue } from '../../loans/return-policy.js';

export function labInventory(data) {
    const lab = state.refs.labs.find(l => l.id === state.user.labId);
    const loans = new Map(state.dashboard.loans.map(l => [l.device_id, l]));
    const rows = data.items.map(d => {
        const loan = loans.get(d.id);
        const status = d.status === 'BORROWED' && loan && overdue(loan) ? 'OVERDUE' : d.status;
        return `<tr><td>${esc(d.code)}</td><td><strong>${esc(d.name)}</strong></td>
            <td>${esc(d.model)}</td><td>${badge(status)}</td><td>${esc(loan?.user_name || '—')}</td>
            <td>${fmt(loan?.due_at)}</td>
            <td><button class="text-btn" data-action="detail" data-id="${d.id}">详情</button></td></tr>`;
    });
    return `<section class="workspace">
        <div class="workspace-title"><h2 class="section-title">${esc(lab?.name || '本实验室')}
          <span class="sub-count">${data.total} 台设备</span></h2>
          <select class="select" id="device-status" aria-label="设备状态">
          ${[['ALL','全部状态'],['AVAILABLE','可预约'],['BORROWED','使用中（含逾期）'],['MAINTENANCE','维护中']]
              .map(([key,name])=>`<option value="${key}" ${state.status===key?'selected':''}>${name}</option>`).join('')}
          </select></div>
        <div class="table-wrap"><table><thead><tr><th>设备编号</th><th>设备名称</th><th>型号 / 规格</th>
          <th>状态</th><th>借用人</th><th>应还时间</th><th>操作</th></tr></thead>
          <tbody>${rows.join('') || '<tr><td colspan="7">没有符合条件的设备</td></tr>'}</tbody></table></div>
        ${pages(data.total,state.page,data.size,'devices')}</section>`;
}
