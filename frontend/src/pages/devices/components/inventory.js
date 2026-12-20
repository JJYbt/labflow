import { api } from '../../../services/api.js';
import { state } from '../../../state.js';

export async function inventory(){
    const items=[];
    for(let page=0;;page++){
        const data=await api('/devices?size=30&page='+page);
        items.push(...data.items);
        if(!data.items.length||items.length>=data.total) return items;
    }
}

// 维修建单专用查询：让后端先筛选 AVAILABLE，再逐页读取全部匹配设备。
// 通用 inventory() 继续返回全部设备，避免影响设备资源页面及其他调用方。
export async function availableInventory(){
    const items=[];
    const pageSize=30;
    let total=Number.POSITIVE_INFINITY;
    for(let page=0;items.length<total;page++){
        const data=await api(`/devices?status=AVAILABLE&page=${page}&size=${pageSize}`);
        const pageItems=Array.isArray(data?.items)?data.items:[];
        items.push(...pageItems.filter(device=>device.status==='AVAILABLE'));

        const reportedTotal=Number(data?.total);
        if(Number.isFinite(reportedTotal)&&reportedTotal>=0) total=reportedTotal;
        else if(pageItems.length<pageSize) total=items.length;

        // 防御异常分页响应，避免后端数据异常时无限请求。
        if(pageItems.length===0||pageItems.length<pageSize) break;
    }
    return items;
}

export function groups(items){
    const grouped=new Map();
    for(const unit of items){
        const key=JSON.stringify([unit.lab_id,unit.category_id,unit.name,unit.model]);
        if(!grouped.has(key)) grouped.set(key,[]);
        grouped.get(key).push(unit);
    }
    const matches=d=>[d.name,d.code,d.model,d.lab_name].some(s=>s.toLowerCase().includes(state.search.trim().toLowerCase()));
    return [...grouped.values()].map(units=>{
        const free=units.filter(u=>u.status==='AVAILABLE');
        const status=free.length?'AVAILABLE':units.every(u=>u.status==='MAINTENANCE')?'MAINTENANCE':'BORROWED';
        const d=free[0]||units.find(u=>u.status==='BORROWED')||units[0];
        return {...d,units,free:free.length,status};
    }).filter(d=>(!state.category||state.category===d.category_id)
        && d.units.some(matches) && (state.status==='ALL'||d.status===state.status))
        .sort((a,b)=>Number(b.image_url.endsWith('.jpg'))-Number(a.image_url.endsWith('.jpg')));
}
