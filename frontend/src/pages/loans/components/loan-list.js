import { imageUrl } from '../../../services/api.js';
import { staff,state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';

import { overdue, requiresLabManager } from '../return-policy.js';
export { overdue };
export function loanCard(l){
    return `<article class="loan-card ${overdue(l)?'late':''}">
      <button class="table-device" data-action="detail" data-id="${l.device_id}"><img src="${esc(imageUrl(l.image_url))}" alt="">
      <div><strong>${esc(l.device_name)} ↗</strong><small>${esc(l.device_code)} · ${esc(l.lab_name)} · ${esc(l.user_name)}</small></div></button>
      <dl><div><dt>借出时间</dt><dd>${fmt(l.borrowed_at)}</dd></div><div><dt>应还时间</dt><dd>${fmt(l.due_at)}</dd></div></dl>
      <div class="loan-bottom">${l.returned_at?'已归还 · '+fmt(l.returned_at):`
        <strong>${overdue(l)?'已逾期':'借用中'}</strong>
        ${!staff()&&!overdue(l)?`<button class="text-btn" data-action="due" data-id="${l.reservation_id}">改约归还时间</button>`:''}
        ${requiresLabManager(l)
            ? '<span class="return-hint">请联系所属实验室管理员确认归还</span>'
            : `<button class="btn btn-primary" data-action="return-loan" data-id="${l.reservation_id}">${staff()?'归还验收':'归还设备'}</button>`}`}</div></article>`;
}
export function loansPage(){
    const tabs=[['全部',()=>true],['逾期未还',overdue],['正在借出',l=>!l.returned_at&&!overdue(l)]];
    if(!staff()) tabs.push(['已归还',l=>l.returned_at]);
    const active=state.loanTab||0;
    const rows=state.loans.filter(tabs[active][1]);
    return `<div class="tabs loan-tabs">${tabs.map(([name,test],i)=>`<button data-action="loan-tab" data-id="${i}" class="tab ${active===i?'active':''}">${name} · ${state.loans.filter(test).length}</button>`).join('')}</div>
      <div class="loan-grid">${rows.map(loanCard).join('')||'<p class="muted">暂无记录</p>'}</div>`;
}
