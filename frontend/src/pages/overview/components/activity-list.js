import { state, staff } from '../../../state.js';
import { labels } from '../../../constants/labels.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { modal, dialog } from '../../../components/dialog.js';
import { overdue, requiresLabManager, reservationStatus } from '../../loans/return-policy.js';

const storage = () => 'labflow-read-' + state.user.id + '-' + [...state.user.roles].sort().join('-')+'-'+state.user.labId;
const seen = () => new Set(JSON.parse(localStorage.getItem(storage()) || '[]'));
export const recordKey = r => ['r',r.id,r.status,r.updated_at].join('_');
export const unread = r => !seen().has(recordKey(r)) && Date.parse(r.updated_at+'+08:00') > Date.now()-30*86400000;

function notices() {
    const {loans,updates=[],repairs=[],recentActivity} = state.dashboard;
    const out = [];
    for (const l of loans) {
        const diff = Date.parse(l.due_at+'+08:00') - Date.now();
        if (diff > 24*3600000) continue;
        const late = overdue(l);
        out.push({key:`due_${l.id}_${l.due_at}_${late}`,type:late?'late':'soon',
            label:late?'已逾期':'即将到期', title:`${staff()?l.user_name+' · ':''}${l.device_name} ${l.device_code}${requiresLabManager(l)?'，请联系'+l.lab_name+'管理员确认归还':''}`, time:l.due_at});
    }
    const events = updates.map(r=>({key:recordKey(r),type:r.status==='APPROVED'?'ok':'booking',
        label:r.status==='APPROVED'?'审批通过':labels[reservationStatus(r)],
        title:`${staff()?r.borrower+' · ':''}${r.name} ${r.code} · #${r.id}`,time:r.updated_at}));
    for(const m of repairs) events.push({key:'m_'+m.id+'_'+m.status,type:'repair',label:'维修 · '+labels[m.status],
        title:`${staff()?m.reporter+' · ':''}${m.name} ${m.code}`,time:m.completed_at||m.created_at});
    for(const a of recentActivity.filter(a=>!['maintenance','reservation'].includes(a.kind)))
        events.push({key:'a_'+a.id,type:'ok',label:a.actor_name,title:a.message,time:a.created_at});
    const read=seen();
    return out.concat(events.sort((a,b)=>b.time.localeCompare(a.time))).filter(n=>!read.has(n.key));
}

export function activityList() {
    return notices().map(n=>`<button class="notice ${n.type}" data-action="read" data-key="${esc(n.key)}">
        <span>${esc(n.label)}</span><div>${esc(n.title)}<small>${['late','soon'].includes(n.type)?'应还 ':''}${fmt(n.time)}</small></div>✓</button>`).join('')
        || '<p class="muted">暂无未读提醒</p>';
}

export function syncNotices(){
    const bell=document.querySelector('.bell-dot');
    if(bell) bell.hidden=!notices().length;
    document.querySelectorAll('[data-feed]').forEach(el=>el.innerHTML=activityList());
    document.querySelectorAll('[data-record]').forEach(el=>el.classList.toggle('unread',!seen().has(el.dataset.record)));
    document.querySelectorAll('[data-status]').forEach(el=>el.classList.toggle('unread',
        (state.dashboard.updates||[]).some(r=>(el.dataset.status==='ALL'||r.status===el.dataset.status)&&unread(r))));
}

export function markRead(key){
    const keys=seen();
    for(const k of key?[key]:notices().map(n=>n.key)) keys.add(k);
    localStorage.setItem(storage(),JSON.stringify([...keys].slice(-4000)));
    syncNotices();
    if(!key && dialog.open) dialog.close();
}

export function showNotifications() {
    modal('最近提醒','点击单条消息标为已读',`<div data-feed>${activityList()}</div>`,
        '<button class="btn btn-primary" data-action="read">知道了 · 全部已读</button>');
}
