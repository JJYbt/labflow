import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { statsPage } from './components/analytics-dashboard.js';
import { csv } from '../../utils/csv.js';
import { months } from './months.js';

export async function loadStatistics() {
    const month=state.month||months().at(-1).key;
    const [data,rows]=await Promise.all([api('/stats'),api('/stats/month?month='+month)]);
    if(month!==(state.month||months().at(-1).key)) return '';
    const countBy=key=>{
        const totals=new Map();
        for(const row of rows) totals.set(row[key],(totals.get(row[key])||0)+1);
        return [...totals].map(([label,count])=>({[key]:label,count})).sort((a,b)=>b.count-a.count);
    };
    state.stats={...data,month,rows,categories:countBy('category_name'),usage:countBy('name').slice(0,6)};
    return statsPage();
}

export function downloadStatistics() {
    const ms = months();
    csv('LabFlow-借用交叉分析.csv', [
        ['设备类别', ...ms.map((m) => `${m.yr}-${m.mo}`)],
        ...state.refs.categories.map((c) => [
            c.name,
            ...ms.map(
                (m) =>
                    state.stats.monthly.find(
                        (r) => r.yr === m.yr && r.mo === m.mo && r.category_name === c.name
                    )?.count || 0
            ),
        ]),
    ]);
}
