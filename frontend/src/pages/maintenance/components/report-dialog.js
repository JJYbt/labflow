import { api } from '../../../services/api.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { modal } from '../../../components/dialog.js';
import { icon } from '../../../components/icon.js';

export async function showReport(id) {
    const r = await api('/reports/' + id);
    const d = await api('/devices/' + r.deviceId);
    modal(
        r.type === 'MAINTENANCE' ? '维修报告' : '归还验收报告',
        d.name + ' · ' + d.code,
        `<div class="detail-meta"><span>记录时间：${fmt(r.createdAt)}</span><span>经办人：${esc(
            r.technician || r.inspector
        )}</span></div><div class="note">${esc(
            r.resolution || r.notes || '已完成设备检查。'
        )}</div><h3 class="section-title" style="font-size:13px;margin-bottom:12px">检查结果</h3>${
            (r.checks || [])
                .map(
                    (c) =>
                        `<div class="report-check ${c.passed ? '' : 'failed'}">${icon(
                            c.passed ? 'check' : 'info'
                        )}<span>${esc(c.name)}</span><strong>${
                            c.passed ? '通过' : '需处理'
                        }</strong></div>`
                )
                .join('') || '<p class="detail-text">未记录单独的检查项目。</p>'
        }`,
        `<button class="btn btn-primary" data-action="close">关闭报告</button>`
    );
}
