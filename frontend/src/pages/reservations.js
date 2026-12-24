import { api } from '../services/api.js';
import { staff, state } from '../state.js';
import { returnLoan } from './loans.js';
import { badge } from '../components/badge.js';
import { csv } from '../utils/csv.js';
import { dialog, formModal, modal } from '../components/dialog.js';
import { empty, intro, pages } from '../components/page.js';
import { esc } from '../utils/escape.js';
import { fmt } from '../utils/date.js';
import { icon } from '../components/icon.js';
import { labels } from '../constants/labels.js';
import { toast } from '../components/toast.js';

function reservationButtons(r) {
    let buttons = [];
    if (staff() && r.status === 'PENDING')
        buttons = [
            ['approve', '通过', 'soft'],
            ['reject', '驳回', 'secondary'],
        ];
    else if (staff() && r.status === 'APPROVED') buttons = [['borrow', '登记借出', 'soft']];
    else if (staff() && r.status === 'BORROWED') buttons = [['return', '归还验收', 'soft']];
    if (
        ['PENDING', 'APPROVED', 'RESCHEDULE_REQUIRED'].includes(r.status) &&
        (staff() || r.user_id === state.user.id)
    )
        buttons.push(['cancel', '取消', 'secondary']);
    return (
        buttons
            .map(
                ([action, label, style]) =>
                    `<button class="btn btn-${style} btn-small" data-action="reservation-action" data-operation="${action}" data-id="${r.id}">${label}</button>`
            )
            .join('') || '<span>—</span>'
    );
}

function reservationsPage(data) {
    return (
        intro(
            staff() ? '每一份预约，都有条不紊。' : '你的探索，从预约开始。',
            '跟进申请、安排使用时段，让设备共享更加顺畅。',
            'RESERVATIONS & SCHEDULING'
        ) +
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">${
            staff() ? '预约管理' : '我的预约'
        }<span class="sub-count">${
            data.total
        } 条记录</span></h2><button class="btn btn-secondary" data-action="export-reservations">${icon(
            'download'
        )}导出本页</button></div><div class="filter-bar"><div class="tabs">${[
            ['ALL', '全部预约'],
            ['PENDING', '待审批'],
            ['APPROVED', '待借出'],
            ['BORROWED', '使用中'],
            ['COMPLETED', '已完成'],
            ['RESCHEDULE_REQUIRED', '需要改约'],
        ]
            .map(
                ([s, n]) =>
                    `<button class="tab ${
                        state.resStatus === s ? 'active' : ''
                    }" data-action="res-status" data-status="${s}">${n}</button>`
            )
            .join('')}</div><button class="text-btn" data-nav="devices">${icon(
            'plus'
        )}新建预约</button></div>${
            data.items.length
                ? `<div class="table-wrap"><table><thead><tr><th>设备 / 预约编号</th><th>借用人</th><th>预约时段</th><th>用途</th><th>状态</th><th>操作</th></tr></thead><tbody>${data.items
                      .map(
                          (r) =>
                              `<tr><td><div class="table-device"><img src="${esc(
                                  r.image_url
                              )}" alt=""><div><strong>${esc(
                                  r.device_name
                              )}</strong><small>LF-R${String(r.id).padStart(
                                  5,
                                  '0'
                              )}</small></div></div></td><td>${esc(
                                  r.user_name
                              )}</td><td class="date-cell">${fmt(r.start_at)}<br>至 ${fmt(
                                  r.end_at
                              )}</td><td title="${esc(r.purpose)}">${esc(
                                  r.purpose.length > 14 ? r.purpose.slice(0, 14) + '…' : r.purpose
                              )}</td><td>${badge(
                                  r.status
                              )}</td><td><div class="table-actions">${reservationButtons(
                                  r
                              )}</div></td></tr>`
                      )
                      .join('')}</tbody></table></div>`
                : empty('当前没有符合条件的预约', '提交新预约，或切换状态查看其他记录。')
        }${pages(data.total, state.resPage, 8, 'reservations')}</section>`
    );
}

function bookingTime(milliseconds) {
    return new Date(milliseconds + 8 * 3600000).toISOString().slice(0, 19);
}

export async function loadReservations() {
    const data = await api(`/reservations?status=${state.resStatus}&page=${state.resPage}&size=8`);
    state.lastReservations = data.items;
    return reservationsPage(data);
}

export async function reserve(id, onSaved) {
    const device = await api('/devices/' + id);
    const now = Date.now();
    const start = Math.ceil((now + 30 * 60000) / 60000) * 60000;
    let selectedSlot, proposal;
    formModal(
        '预约设备',
        `${device.name} · ${device.lab_name}`,
        `
        <div class="table-device" style="margin-bottom:23px"><img src="${esc(
            device.image_url
        )}" alt="">
            <div><strong>${esc(device.name)}</strong><small>${esc(device.model)}</small></div></div>
        <div class="field-row">
            <div class="field"><label for="startAt">开始时间（北京时间）</label>
                <input id="startAt" name="startAt" type="datetime-local" step="1" min="${bookingTime(
                    now
                )}" value="${bookingTime(start)}" required></div>
            <div class="field"><label for="endAt">结束时间（北京时间）</label>
                <input id="endAt" name="endAt" type="datetime-local" step="1" value="${bookingTime(
                    start + 120 * 60000
                )}" required></div>
        </div>
        <div class="field"><button id="find-booking-slots" class="btn btn-secondary" type="button">查询候选时段</button>
            <div id="booking-slots" class="booking-slots" aria-live="polite"></div></div>
        <div class="field"><label for="purpose">实验用途</label>
            <textarea id="purpose" name="purpose" maxlength="300" placeholder="简单描述你的实验用途" required></textarea></div>
        <div class="note">提交后进入待审批。通过后，可在预约开始前 1 小时内办理借出。</div>
    `,
        '提交预约',
        async (fd) => {
            const input = {
                deviceId: id,
                startAt: fd.get('startAt'),
                endAt: fd.get('endAt'),
                purpose: fd.get('purpose'),
            };
            if (selectedSlot?.startAt === input.startAt && selectedSlot.endAt === input.endAt) {
                const inputKey = JSON.stringify(input);
                if (proposal?.inputKey !== inputKey) {
                    const draft = await api('/reservation-proposals', {
                        method: 'POST',
                        body: input,
                    });
                    proposal = { inputKey, id: draft.proposalId };
                }
                const confirmed = await api(`/reservation-proposals/${proposal.id}/confirm`, {
                    method: 'POST',
                });
                if (confirmed.status !== 'PENDING') {
                    toast(
                        `预约 #${confirmed.reservationId} · ${
                            labels[confirmed.status] || confirmed.status
                        }`
                    );
                    return;
                }
            } else {
                await api('/reservations', { method: 'POST', body: input });
            }
            toast('预约已提交，等待管理员审批');
        },
        onSaved
    );

    const startInput = dialog.querySelector('#startAt');
    const endInput = dialog.querySelector('#endAt');
    const findButton = dialog.querySelector('#find-booking-slots');
    const slotsElement = dialog.querySelector('#booking-slots');
    findButton.onclick = async () => {
        const startTime = Date.parse(startInput.value + '+08:00');
        const endTime = Date.parse(endInput.value + '+08:00');
        const durationMinutes = (endTime - startTime) / 60000;
        if (
            !Number.isInteger(durationMinutes) ||
            durationMinutes <= 0 ||
            durationMinutes > 7 * 24 * 60
        ) {
            slotsElement.textContent =
                '请选择有效的开始和结束时间，预约时长须为整分钟且最多 7 天。';
            return;
        }
        const windowEnd = bookingTime(
            Math.min(endTime + 24 * 3600000, startTime + 7 * 24 * 3600000)
        );
        const query = new URLSearchParams({
            windowStart: startInput.value,
            windowEnd,
            durationMinutes,
        });
        findButton.disabled = true;
        slotsElement.textContent = '正在查询…';
        try {
            const result = await api(`/devices/${id}/availability?${query}`);
            slotsElement.replaceChildren();
            if (!result.slots.length) {
                slotsElement.textContent =
                    { MAINTENANCE: '设备正在维修。', OVERDUE_LOAN: '设备已逾期未归还。' }[
                        result.reason
                    ] || '这个查询窗口内没有满足时长的候选时段。';
                return;
            }
            for (const slot of result.slots) {
                const button = document.createElement('button');
                button.type = 'button';
                button.className = 'btn btn-secondary';
                button.textContent = `${fmt(slot.startAt)} 至 ${fmt(slot.endAt)}`;
                button.onclick = () => {
                    startInput.value = slot.startAt;
                    endInput.value = slot.endAt;
                    selectedSlot = { startAt: startInput.value, endAt: endInput.value };
                    proposal = null;
                    slotsElement.textContent = '已填入候选时段，请核对时间并填写实验用途。';
                };
                slotsElement.appendChild(button);
            }
        } catch (error) {
            slotsElement.textContent = error.message;
        } finally {
            findButton.disabled = false;
        }
    };
}

export function reservationAction(id, action, onSaved) {
    if (action === 'return') return returnLoan(id, onSaved);
    const label = {
        approve: '通过预约',
        reject: '驳回预约',
        cancel: '取消预约',
        borrow: '登记借出',
    }[action];
    const r = state.lastReservations.find((x) => x.id === id);
    formModal(
        label,
        r ? `${r.device_name} · ${r.user_name}` : '请确认操作',
        `<div class="note">${
            {
                approve: '审批时将再次检查设备状态和时间冲突，只有可用时段才能通过。',
                reject: '申请人将看到预约已驳回，可重新选择时间申请。',
                cancel: '取消后将释放已批准的时段，需要使用时可重新预约。',
                borrow: '请确认设备已经交接给借用人，配件齐全且状态正常。',
            }[action]
        }</div><div class="field"><label for="action-note">备注（选填）</label><textarea id="action-note" name="note" maxlength="300" placeholder="补充本次操作的说明…"></textarea></div>`,
        label,
        async (fd) => {
            await api(`/reservations/${id}/actions`, {
                method: 'POST',
                body: { action, note: fd.get('note') },
            });
            toast(label + '成功');
        },
        onSaved
    );
}

export function guide() {
    modal(
        '设备借用指南',
        '把准备交给流程，把精力留给实验。',
        `${[
            ['寻找设备', '按类别、型号或设备状态筛选，查看设备详情与已占用时段。'],
            ['提交预约', '填写实验用途和使用时间，等待实验室管理员审批。'],
            ['办理借出', '预约通过后，可在开始前 1 小时内联系管理员完成设备交接。'],
            ['归还验收', '按时归还，由管理员检查外观、功能与配件；发现异常将进入维修流程。'],
        ]
            .map(
                ([t, d], i) =>
                    `<div class="guide-step"><span>${
                        i + 1
                    }</span><div><strong>${t}</strong>${d}</div></div>`
            )
            .join('')}`,
        `<button class="btn btn-primary" data-action="close">了解，开始探索 ${icon(
            'arrow'
        )}</button>`
    );
}

export function downloadReservations() {
    csv('LabFlow-预约记录.csv', [
        ['预约编号', '设备', '借用人', '开始时间', '结束时间', '用途', '状态'],
        ...state.lastReservations.map((r) => [
            r.id,
            r.device_name,
            r.user_name,
            r.start_at,
            r.end_at,
            r.purpose,
            labels[r.status],
        ]),
    ]);
}
