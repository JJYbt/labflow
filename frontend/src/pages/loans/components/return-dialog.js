import { api } from '../../../services/api.js';
import { staff, state } from '../../../state.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';
import { requiresLabManager, returnHint } from '../return-policy.js';

export function returnLoan(id, onSaved) {
    const loan = state.route === 'reservations'
        ? state.lastReservations.find(item => item.id === id)
        : state.loans.find(item => item.reservation_id === id);
    if (!loan || requiresLabManager(loan)) {
        toast(loan ? returnHint : '借用记录已变化，请刷新', true);
        return;
    }
    const checks = ['外观完整', '功能正常', '配件齐全'];
    formModal(
        staff()?'归还验收':'自助归还',
        loan?.device_name || '检查设备状态并完成归还。',
        `
        <div class="field"><label for="condition">设备状况</label>
            <select id="condition" name="condition"><option value="GOOD">设备完好，恢复可用</option>
                <option value="DAMAGED">发现异常，转入维修</option></select></div>
        <div class="field"><span>检查项</span>${checks
            .map(
                (name, i) =>
                    `<label class="checkbox-row"><input type="checkbox" name="check${i}" checked>${name}</label>`
            )
            .join('')}</div>
        <div class="field"><label for="return-note">归还备注</label>
            <textarea id="return-note" name="note" maxlength="500" placeholder="发现异常时请描述故障"></textarea></div>
        <div class="note">异常归还会创建维修工单，并把受影响的已批准预约标记为「需要改约」。</div>
    `,
        '确认归还',
        async (fd) => {
            if (requiresLabManager(loan)) throw new Error(returnHint);
            const condition = fd.get('condition');
            const note = fd.get('note').trim();
            if (condition === 'DAMAGED' && !note) throw new Error('请描述发现的异常');
            const result = await api(`/reservations/${id}/actions`, {
                method: 'POST',
                body: {
                    action: 'return',
                    condition,
                    note,
                    checks: checks.map((name, i) => ({ name, passed: fd.has('check' + i) })),
                },
            });
            toast(
                result.maintenanceOrderId
                    ? `归还完成，已创建维修工单 #${result.maintenanceOrderId}`
                    : '归还验收完成，报告已提交保存'
            );
        },
        onSaved
    );
}
