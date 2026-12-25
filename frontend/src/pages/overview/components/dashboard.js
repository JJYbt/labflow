import { catalogPanel, loanSummary } from './catalog.js';
import { state,staff,admin } from '../../../state.js';
import { activityList } from './activity-list.js';
import { loanCard, overdue } from '../../loans/components/loan-list.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { badge } from '../../../components/badge.js';

export function overviewPage() {
    const {loans, pendingReservations, updates=[]} = state.dashboard;
    state.loans=loans;
    const block=(title,items)=>`<section class="panel"><div class="panel-title"><h2 class="section-title">${title} · ${items.length}</h2>
        <button class="text-btn" data-nav="loans">借还记录 →</button></div>
        ${items.map(loanCard).join('')||'<p class="muted">暂无记录</p>'}</section>`;
    const late = loans.filter(overdue);
    const current = loans.filter(l => !overdue(l));
    const pending=updates.filter(r=>['PENDING','APPROVED','RESCHEDULE_REQUIRED'].includes(r.status));
    return `<div class="two-column"><div class="stack">
        ${admin() ? catalogPanel() : ''}
        ${staff()?`<button class="summary" data-action="res-status" data-status="PENDING">待审批预约 <b>${pendingReservations}</b> 查看预约 →</button>`:''}
        ${admin() ? loanSummary(late.length, current.length) :
            block('逾期未还', late) + block('当前借用', current)}
        ${!staff()&&pending.length?`<section class="panel"><h2 class="section-title">我的待办</h2>${pending.map(r=>`<div class="activity">${badge(r.status)}<div>${esc(r.name)} · ${esc(r.code)} · ${fmt(r.start_at)}
            ${r.status==='APPROVED'?'<p>审批已通过，管理员登记借出后将显示在当前借用中。</p>':''}</div>
            <button class="text-btn" data-action="reschedule" data-id="${r.id}" data-device="${r.device_id}">改约</button></div>`).join('')}</section>`:''}
        </div><section class="panel feed-panel"><div class="panel-title"><h2 class="section-title">最近动态</h2><button class="text-btn" data-action="read">全部已读</button></div>
        <div data-feed>${activityList()}</div></section></div>`;
}
