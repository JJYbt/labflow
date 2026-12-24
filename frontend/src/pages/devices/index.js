import { api } from '../../services/api.js';
import { labInventory } from './components/lab-inventory.js';
import { state, staff, admin } from '../../state.js';
import { devicesPage } from './components/device-list.js';
import { inventory,groups } from './components/inventory.js';
import { unitList } from './components/unit-list.js';
import { metricTypes } from '../../components/device-metrics.js';
export { toggleFavorite } from './components/device-card.js';
export { detail } from './components/device-details.js';
export { editDevice } from './components/device-form.js';

export function queryLabDevices() {
    const params = new URLSearchParams({page:state.page, size:10, search:state.search, status:state.status});
    return api('/devices?' + params);
}

export async function loadDevices(){
    if (staff() && !admin()) {
        const [data, dashboard] = await Promise.all([queryLabDevices(), api('/dashboard')]);
        state.dashboard = dashboard;
        return labInventory(data);
    }
    const items=await inventory();
    state.inventory=items;
    const list=groups(items);
    state.page=Math.min(state.page,Math.max(0,Math.ceil(list.length/6)-1));
    state.lastDevices=list.slice(state.page*6,state.page*6+6);
    return devicesPage({items:state.lastDevices,total:list.length});
}

export async function loadUnits(){
    const all=await inventory();
    const filter=state.unitFilter;
    const group=groupsForUnit(all,filter);
    const title=metricTypes.find(([key])=>filter===key)?.[1]||'型号明细';
    return `<section class="panel"><div class="panel-title"><h2 class="section-title">${title} · ${group.length} 台</h2>
      <button class="text-btn" data-nav="devices">← 返回设备资源</button></div>${unitList(group)}</section>`;
}

function groupsForUnit(all,filter){
    if(Array.isArray(filter)) return all.filter(u=>filter.includes(u.id));
    return all.filter(u=>filter==='ALL'||u.status===filter);
}
