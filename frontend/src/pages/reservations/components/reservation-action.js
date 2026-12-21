import { api } from '../../../services/api.js';
import { state } from '../../../state.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';
import { returnLoan } from '../../loans/components/return-dialog.js';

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
