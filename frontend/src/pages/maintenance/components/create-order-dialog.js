import { availableInventory, inventory } from '../../devices/components/inventory.js';
import { api } from '../../../services/api.js';
import { admin, staff, state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';

export async function addMaintenance(onSaved) {
    const items = staff()
        ? await availableInventory()
        : await inventory();
    // 保留原有角色规则：工作人员只能选择本实验室设备；管理员可跨实验室选择。
    const devices = items.filter(
        (d) => !staff() ? d.status !== 'MAINTENANCE' : d.status === 'AVAILABLE' && (admin() || d.lab_id === state.user.labId)
    );
    if (!devices.length) return toast('当前没有可提交工单的设备', true);
    formModal(
        '新建维修工单',
        !staff()?'管理员通过后进入检修。':'提交后设备将暂停预约，并处理受影响的预约。',
        `<div class="field"><label for="repair-device">选择设备</label><select id="repair-device" name="deviceId">${devices
            .map((d) => `<option value="${d.id}">${esc(d.name)} · ${esc(d.code)}</option>`)
            .join(
                ''
            )}</select></div><div class="field"><label for="faultType">故障类型</label><select id="faultType" name="faultType">${[
            '电气故障',
            '机械故障',
            '光学故障',
            '校准异常',
            '其他问题',
        ]
            .map((t) => `<option>${t}</option>`)
            .join(
                ''
            )}</select></div><div class="field"><label for="fault-description">故障描述</label><textarea id="fault-description" name="description" required maxlength="1000" placeholder="描述故障现象、发生时间和已尝试的处理…"></textarea></div>`,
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
            toast('工单已提交');
        },
        onSaved
    );
}
