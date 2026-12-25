import { esc } from '../../../utils/escape.js';
import { badge } from '../../../components/badge.js';
import { admin } from '../../../state.js';
import { unitStatus } from '../../loans/return-policy.js';

export function unitList(units){
    return `<div class="table-wrap"><table><thead><tr><th>设备编号</th><th>设备</th><th>实验室</th><th>状态</th><th>操作</th></tr></thead><tbody>${units.map(d=>
        `<tr><td>${esc(d.code)}</td><td>${esc(d.name)}</td><td>${esc(d.lab_name)}</td><td>${badge(unitStatus(d,'正在使用'))}</td>
         <td><div class="table-actions"><button class="text-btn" data-action="detail" data-id="${d.id}">详情</button>
         ${admin()?`<button class="text-btn" data-action="edit-device" data-id="${d.id}">编辑</button>`:''}
         ${d.status==='AVAILABLE'?`<button class="btn btn-soft btn-small" data-action="reserve" data-id="${d.id}">预约</button>`:''}</div></td></tr>`).join('')}</tbody></table>
         ${units.length?'':'<p class="muted">当前没有符合条件的设备</p>'}</div>`;
}
