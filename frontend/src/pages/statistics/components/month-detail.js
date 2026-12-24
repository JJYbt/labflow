import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { overdue } from '../../loans/return-policy.js';
import { badge } from '../../../components/badge.js';

export function monthDetail(rows,month){
    if(!rows.length) return `<section class="panel month-detail">${month} 暂无借用记录</section>`;
    const returned=rows.filter(l=>l.returned_at).length;
    const late=rows.filter(l=>Date.parse(l.due_at+'+08:00')<(l.returned_at?Date.parse(l.returned_at+'+08:00'):Date.now())).length;
    const devices=new Set(rows.map(l=>l.code)).size;
    return `<section class="panel month-detail"><div class="panel-title"><h2 class="section-title">${month} 借用明细</h2></div>
      <div class="facts">${[['涉及设备',devices],['已归还',returned],['未归还',rows.length-returned],['发生逾期',late]]
      .map(([name,value])=>`<div>${name}<strong>${value}</strong></div>`).join('')}</div>
      <div class="table-wrap"><table><thead><tr><th>设备</th><th>编号</th><th>分类</th><th>借用人</th><th>借出</th><th>应还</th><th>实际归还</th></tr></thead>
      <tbody>${rows.map(l=>`<tr><td>${esc(l.name)}</td><td>${esc(l.code)}</td><td>${esc(l.category_name)}</td><td>${esc(l.borrower)}</td><td>${fmt(l.borrowed_at)}</td><td>${fmt(l.due_at)}</td><td>${l.returned_at?fmt(l.returned_at):overdue(l)?badge('OVERDUE'):'未归还'}</td></tr>`).join('')}</tbody></table></div></section>`;
}
