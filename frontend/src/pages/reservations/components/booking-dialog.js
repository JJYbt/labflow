import { api, imageUrl } from '../../../services/api.js';
import { dialog, formModal } from '../../../components/dialog.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { labels } from '../../../constants/labels.js';
import { toast } from '../../../components/toast.js';

function bookingTime(milliseconds) {
    return new Date(milliseconds + 8 * 3600000).toISOString().slice(0, 19);
}

export async function reserve(id, onSaved, previousId) {
    const device = await api('/devices/' + id);
    const now = Date.now();
    const start = Math.ceil((now + 30 * 60000) / 60000) * 60000;
    let selectedSlot, proposal;
    formModal(
        previousId?'改约 · 提交后原预约取消，重新审批':'预约设备',
        `${device.name} · ${device.code} · ${device.lab_name}`,
        `
        <div class="table-device" style="margin-bottom:23px"><img src="${esc(
            imageUrl(device.image_url)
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
        <div class="note">同一台设备的预约时段不能与本人已有预约重叠。审批通过后，最早可提前 1 小时办理借出。</div>
    `,
        '提交预约',
        async (fd) => {
            const input = {
                deviceId: id,
                startAt: fd.get('startAt'),
                endAt: fd.get('endAt'),
                purpose: fd.get('purpose'),
            };
            if (previousId) {
                await api(`/reservations/${previousId}/reschedule`, {method:'POST',body:input});
            } else if (selectedSlot?.startAt === input.startAt && selectedSlot.endAt === input.endAt) {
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
        if (previousId) query.set('rescheduleId', previousId);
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
