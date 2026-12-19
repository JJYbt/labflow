import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { reservationsPage } from './components/reservation-list.js';
import { csv } from '../../utils/csv.js';
import { labels } from '../../constants/labels.js';
export { reserve } from './components/booking-dialog.js';
export { reservationAction } from './components/reservation-action.js';
export { guide } from './components/booking-guide.js';

export async function loadReservations() {
    state.dashboard=await api('/dashboard');
    const data = await api(`/reservations?status=${state.resStatus}&page=${state.resPage}&size=8`);
    state.lastReservations = data.items;
    return reservationsPage(data);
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
