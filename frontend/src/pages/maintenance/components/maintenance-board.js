import { imageUrl } from '../../../services/api.js';
import { staff, state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { icon } from '../../../components/icon.js';


export function maintenancePage() {
    return (
        `<div class="workspace-title"><h2 class="section-title">维修工单 <span class="sub-count">${
            state.maintenance.length
        } 条</span></h2>${
            state.user
                ? `<button class="btn btn-primary" data-action="add-maintenance">${icon(
                      'plus'
                  )}新建工单</button>`
                : ''
        }</div><div class="kanban">${[
            ['OPEN', '待处理'],
            ['IN_PROGRESS', '维修中'],
            ['COMPLETED', '已完成'],
        ]
            .map(([s, n]) => {
                const items = state.maintenance.filter((m) => m.status === s);
                return `<section class="kanban-column"><div class="kanban-title"><span>${n}</span><span>${
                    items.length
                }</span></div>${
                    items
                        .map(
                            (m) =>
                                `<article class="repair-card"><div class="repair-number"><span>LF-M${String(
                                    m.id
                                ).padStart(4, '0')}</span><span>${fmt(
                                    m.created_at,
                                    'date'
                                )}</span></div><div class="table-device"><img src="${esc(
                                    imageUrl(m.image_url)
                                )}" alt=""><div><strong>${esc(m.device_name)}</strong><small>${esc(
                                    m.lab_name+" · "+m.code+" · "+m.reporter_name
                                )}</small></div></div><span class="tag">${esc(
                                    m.fault_type
                                )}</span><p style="margin-top:12px">${esc(m.description)}</p>${
                                    m.resolution
                                        ? `<p style="margin-top:9px">处理结果：${esc(
                                              m.resolution
                                          )}</p>`
                                        : ''
                                }${
                                    staff() && s !== 'COMPLETED'
                                        ? `<button class="btn btn-${
                                              s === 'OPEN' ? 'secondary' : 'primary'
                                          }" data-action="maintenance-action" data-operation="${
                                              s === 'OPEN' ? 'start' : 'complete'
                                          }" data-id="${m.id}">${icon(
                                              s === 'OPEN' ? 'tool' : 'check'
                                          )}${s === 'OPEN' ? '通过并检修' : '验收通过'}</button>`
                                        : ''
                                }${
                                    m.report_id && staff()
                                        ? `<button class="btn btn-secondary" data-action="report" data-id="${esc(
                                              m.report_id
                                          )}">${icon('list')}查看维修报告</button>`
                                        : ''
                                }</article>`
                        )
                        .join('') ||
                    '<div class="empty" style="padding:50px 5px"><p>当前没有工单</p></div>'
                }</section>`;
            })
            .join('')}</div>`
    );
}
