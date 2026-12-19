import { api } from '../services/api.js';
import { admin, staff, state } from '../state.js';
import { esc } from '../utils/escape.js';
import { fmt } from '../utils/date.js';
import { formModal, modal } from '../components/dialog.js';
import { icon } from '../components/icon.js';
import { intro } from '../components/page.js';
import { toast } from '../components/toast.js';

function maintenancePage() {
    return (
        intro(
            '照顾好设备，也照顾每次探索。',
            '及时处理故障，让实验设备保持最佳状态。',
            'MAINTENANCE & CARE'
        ) +
        `<div class="workspace-title"><h2 class="section-title">维修工单 <span class="sub-count">${
            state.maintenance.length
        } 条</span></h2>${
            staff()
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
                                    m.image_url
                                )}" alt=""><div><strong>${esc(m.device_name)}</strong><small>${esc(
                                    m.lab_name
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
                                          )}${s === 'OPEN' ? '开始处理' : '完成维修'}</button>`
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

export async function loadMaintenance() {
    state.maintenance = await api('/maintenance');
    return maintenancePage();
}

/**
 * 设备接口单页最多返回 30 条。维修建单不能只读取第一页，
 * 否则第 31 台及后续页的可用设备不会出现在选择器中。
 * 这里按接口返回的 total 遍历全部页，并在前端继续执行原有实验室范围过滤。
 */
async function loadAvailableDevices() {
    const pageSize = 30;
    let page = 0;
    let total = Number.POSITIVE_INFINITY;
    const devicesById = new Map();

    while (devicesById.size < total) {
        const result = await api(
            `/devices?status=AVAILABLE&page=${page}&size=${pageSize}`
        );
        const items = Array.isArray(result?.items) ? result.items : [];

        for (const device of items) {
            // 后端已按 AVAILABLE 过滤；保留状态判断作为前端防御性校验。
            if (device.status === 'AVAILABLE') {
                devicesById.set(device.id, device);
            }
        }

        const reportedTotal = Number(result?.total);
        if (Number.isFinite(reportedTotal) && reportedTotal >= 0) {
            total = reportedTotal;
        } else if (items.length < pageSize) {
            total = devicesById.size;
        }

        // 防止异常分页响应导致无限请求。
        if (items.length === 0 || items.length < pageSize) {
            break;
        }
        page += 1;
    }

    return [...devicesById.values()].filter(
        (device) => admin() || device.lab_id === state.user.labId
    );
}

export async function addMaintenance(onSaved) {
    const devices = await loadAvailableDevices();
    if (!devices.length) return toast('当前没有可提交工单的设备', true);

    formModal(
        '新建维修工单',
        '提交后设备将暂停预约，并处理受影响的预约。',
        `<div class="field"><label for="repair-device">选择设备</label><select id="repair-device" name="deviceId">${devices
            .map((d) => `<option value="${d.id}">${esc(d.name)} · ${esc(d.code)}</option>`)
            .join('')}</select></div><div class="field"><label for="faultType">故障类型</label><select id="faultType" name="faultType">${[
            '电气故障',
            '机械故障',
            '光学故障',
            '校准异常',
            '其他问题',
        ]
            .map((t) => `<option>${t}</option>`)
            .join('')}</select></div><div class="field"><label for="fault-description">故障描述</label><textarea id="fault-description" name="description" required maxlength="1000" placeholder="描述故障现象、发生时间和已尝试的处理…"></textarea></div>`,
        '提交工单',
        async (fd) => {
            await api('/maintenance', {
                method: 'POST',
                body: {
                    deviceId: Number(fd.get('deviceId')),
                    faultType: fd.get('faultType'),
                    description: fd.get('description'),
                },
            });
            toast('维修工单已创建，设备已暂停预约');
        },
        onSaved
    );
}

export function maintenanceAction(id, action, onSaved) {
    const m = state.maintenance.find((x) => x.id === id);
    formModal(
        action === 'start' ? '开始处理工单' : '完成维修',
        m?.device_name || '',
        action === 'start'
            ? '<div class="note">确认接手此工单，设备将保持维修状态。</div>'
            : `<div class="field"><label for="resolution">维修结果</label><textarea id="resolution" name="note" required maxlength="1000" placeholder="记录维修措施、更换部件与复测结果…"></textarea></div><label class="checkbox-row"><input type="checkbox" name="verified" required>已完成复测，确认设备可以恢复使用</label>`,
        action === 'start' ? '开始处理' : '完成并恢复使用',
        async (fd) => {
            await api(`/maintenance/${id}/actions`, {
                method: 'POST',
                body: {
                    action,
                    note: fd.get('note') || '',
                    checks: [{ name: '维修后功能复测', passed: fd.has('verified') }],
                },
            });
            toast(action === 'start' ? '工单已进入维修流程' : '维修完成，设备已恢复可用');
        },
        onSaved
    );
}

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
