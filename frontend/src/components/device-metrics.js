import { staff } from '../state.js';
import { icon } from './icon.js';

export const metricTypes=[
    ['ALL','全部设备','box'], ['AVAILABLE','可预约设备','check'],
    ['BORROWED','正在使用','clock'], ['MAINTENANCE','维护中','tool']
];
export function metrics(items){
    return `<div class="metrics ${staff()?'':'personal'}">${metricTypes.filter(([key])=>staff()||key!=='BORROWED')
        .map(([key,label,symbol])=>`<button class="metric" data-action="units" data-filter="${key}">
        <div><div class="metric-label">${label} ↗</div><div class="metric-value">${items.filter(d=>key==='ALL'||key===d.status).length}<small>台</small></div></div>
        <div class="metric-icon">${icon(symbol)}</div></button>`).join('')}</div>`;
}
