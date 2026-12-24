import { staff, state } from '../../state.js';

// 时间字段来自服务端的北京时间，和 Db.now() 一样精确到秒。
export function overdue(loan) {
    return !loan.returned_at && Date.parse(loan.due_at + '+08:00') < Math.floor(Date.now() / 1000) * 1000;
}

// 逾期是展示状态。业务状态仍为 BORROWED，保留管理员验收入口。
export function reservationStatus(record) {
    if (record.status !== 'BORROWED') return record.status;
    const loan = record.due_at ? record : state.dashboard?.loans?.find(l => l.reservation_id === record.id);
    return loan && overdue(loan) ? 'OVERDUE' : record.status;
}

export function unitStatus(device, borrowedLabel) {
    if (device.status !== 'BORROWED') return device.status;
    const loan = staff() && state.dashboard?.loans?.find(l => l.device_id === device.id);
    return loan && overdue(loan) ? 'OVERDUE' : borrowedLabel;
}

export function requiresLabManager(loan) {
    return overdue(loan) && !(state.user.roles.includes('MANAGER') && state.user.labId === loan.lab_id);
}

export const returnHint = '已逾期，请联系设备所属实验室管理员确认归还';
