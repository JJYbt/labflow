import { api } from '../services/api.js';
import { state } from '../state.js';
import { csv } from '../utils/csv.js';
import { empty, intro } from '../components/page.js';
import { esc } from '../utils/escape.js';
import { icon } from '../components/icon.js';

function months() {
    return Array.from({ length: 6 }, (_, i) => {
        const date = new Date();
        date.setDate(1);
        date.setMonth(date.getMonth() - 5 + i);
        return {
            yr: date.getFullYear(),
            mo: date.getMonth() + 1,
            label: `${date.getMonth() + 1}月`,
        };
    });
}

function statsPage() {
    const s = state.stats,
        ms = months(),
        colors = ['#719c7d', '#a9c2a1', '#d1d9b9', '#b4c9c3'];
    const total = s.categories.reduce((n, x) => n + x.count, 0);
    let offset = 0;
    const gradient = s.categories
        .map((c, i) => {
            const begin = offset;
            offset += (c.count / (total || 1)) * 100;
            return `${colors[i % 4]} ${begin}% ${offset}%`;
        })
        .join(',');
    const values = ms.map((m) =>
            s.monthly.filter((r) => r.yr === m.yr && r.mo === m.mo).reduce((n, r) => n + r.count, 0)
        ),
        max = Math.max(4, ...values);
    const categoryNames = state.refs.categories.map((c) => c.name);
    return (
        intro(
            '让数据，讲述实验室的故事。',
            '从资源分布到借用趋势，用清晰的数据支持每一次安排。',
            'INSIGHTS & ANALYTICS'
        ) +
        `<div class="two-column"><section class="panel"><div class="panel-title"><h2 class="section-title">近六个月借用趋势</h2><span class="sub-count">单位：次</span></div><div class="chart"><svg viewBox="0 0 500 220" role="img" aria-label="近六个月借用次数：${values.join(
            '、'
        )}">${[0, 1, 2, 3, 4]
            .map(
                (i) =>
                    `<line x1="35" y1="${180 - i * 38}" x2="490" y2="${
                        180 - i * 38
                    }" stroke="#edf2e9" stroke-dasharray="3 4"/><text x="22" y="${
                        184 - i * 38
                    }" text-anchor="end" class="chart-label">${Math.round((max * i) / 4)}</text>`
            )
            .join('')}${values
            .map(
                (v, i) =>
                    `<rect class="chart-bar" x="${59 + i * 73}" y="${
                        180 - (v / max) * 152
                    }" width="31" height="${Math.max(2, (v / max) * 152)}" rx="5"><title>${
                        ms[i].label
                    }：${v} 次</title></rect><text x="${74 + i * 73}" y="${
                        170 - (v / max) * 152
                    }" text-anchor="middle" class="chart-label">${v}</text><text x="${
                        74 + i * 73
                    }" y="205" text-anchor="middle" class="chart-label">${ms[i].label}</text>`
            )
            .join(
                ''
            )}</svg></div></section><section class="panel"><div class="panel-title"><h2 class="section-title">设备类别分布</h2><span class="sub-count">${total} 台</span></div><div class="donut-wrap"><div class="donut" style="background:conic-gradient(${
            gradient || '#eee 0% 100%'
        })"><div class="donut-center"><strong>${total}</strong><small>设备总数</small></div></div><div class="legend">${s.categories
            .map(
                (c, i) =>
                    `<div class="legend-item"><span class="legend-dot" style="background:${
                        colors[i % 4]
                    }"></span>${esc(c.category_name)}<strong>${c.count}</strong></div>`
            )
            .join(
                ''
            )}</div></div></section></div><section class="workspace" style="margin-top:22px"><div class="workspace-title"><h2 class="section-title">借用交叉分析 <span class="sub-count">设备类别 × 月份</span></h2><button class="btn btn-secondary" data-action="export-stats">${icon(
            'download'
        )}导出分析表</button></div><div class="table-wrap"><table class="heatmap"><thead><tr><th>设备类别</th>${ms
            .map(
                (m) => `<th style="text-align:center">${m.yr}.${String(m.mo).padStart(2, '0')}</th>`
            )
            .join('')}<th>合计</th></tr></thead><tbody>${categoryNames
            .map((name) => {
                const row = ms.map(
                    (m) =>
                        s.monthly.find(
                            (r) => r.yr === m.yr && r.mo === m.mo && r.category_name === name
                        )?.count || 0
                );
                return `<tr><td style="text-align:left">${esc(name)}</td>${row
                    .map(
                        (v) =>
                            `<td><span class="heat-cell" style="background:rgba(100,155,112,${
                                0.04 + Math.min(v / 10, 1) * 0.33
                            })">${v}</span></td>`
                    )
                    .join('')}<td>${row.reduce((a, b) => a + b, 0)}</td></tr>`;
            })
            .join(
                ''
            )}</tbody></table></div><div class="note">按实际借出时间统计；颜色越深表示该月借用次数越多。</div></section><div class="two-column" style="margin-top:22px"><section class="panel"><div class="panel-title"><h2 class="section-title">设备使用排行</h2></div>${s.usage
            .map(
                (x) =>
                    `<div class="usage-item"><div class="usage-label"><span>${esc(
                        x.name
                    )}</span><span>${
                        x.count
                    } 次</span></div><div class="progress"><span style="width:${Math.max(
                        2,
                        (x.count / Math.max(1, ...s.usage.map((x) => x.count))) * 100
                    )}%"></span></div></div>`
            )
            .join(
                ''
            )}</section><section class="panel"><div class="panel-title"><h2 class="section-title">故障交叉分析</h2><span class="sub-count">实验室 × 故障类型</span></div>${
            s.faults.length
                ? `<table><thead><tr><th>实验室</th><th>故障类型</th><th>工单数</th></tr></thead><tbody>${s.faults
                      .map(
                          (f) =>
                              `<tr><td>${esc(f.lab_name)}</td><td>${esc(f.fault_type)}</td><td>${
                                  f.count
                              }</td></tr>`
                      )
                      .join('')}</tbody></table>`
                : empty('暂无故障记录', '设备状态良好，继续保持。')
        }</section></div>`
    );
}

export async function loadStatistics() {
    state.stats = await api('/stats');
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
