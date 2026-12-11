import { api } from '../services/api.js';
import { state } from '../state.js';
import { badge } from '../components/badge.js';
import { empty, intro, pages } from '../components/page.js';
import { esc } from '../utils/escape.js';

export async function loadBookingDevices() {
    const query = new URLSearchParams({ search: state.search, page: state.page, size: 8 });
    const { items, total } = await api('/devices?' + query);
    const cards = items.map((device) => {
        const action = device.status === 'MAINTENANCE'
            ? '<span class="tag">维修期间暂停预约</span>'
            : `<button class="btn btn-primary btn-small" data-action="reserve" data-id="${device.id}">预约设备</button>`;
        return `<article class="device-card"><div class="device-body">
            <h3>${esc(device.name)}</h3><p>${esc(device.model)} · ${esc(device.lab_name)}</p>
            <div class="device-actions">${badge(device.status)}${action}</div>
        </div></article>`;
    });
    const content = cards.length
        ? `<div class="device-grid">${cards.join('')}</div>${pages(total, state.page, 8, 'devices')}`
        : empty('暂无可显示的设备', '试试其他设备名称、型号或编号。');
    return intro('设备预约', '选择实验室设备，查询空闲时段后提交申请。') + content;
}
