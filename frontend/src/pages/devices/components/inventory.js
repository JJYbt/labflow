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
