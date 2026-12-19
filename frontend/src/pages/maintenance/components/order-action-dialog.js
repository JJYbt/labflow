import { api } from '../../../services/api.js';
import { state } from '../../../state.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';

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
