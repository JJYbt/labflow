import { staff, admin } from '../../../state.js';
import { api, imageUrl } from '../../../services/api.js';
import { badge } from '../../../components/badge.js';
import { esc } from '../../../utils/escape.js';
import { fmt } from '../../../utils/date.js';
import { modal } from '../../../components/dialog.js';
import { icon } from '../../../components/icon.js';
import { unitStatus, reservationStatus } from '../../loans/return-policy.js';

export async function detail(id) {
    const d = await api('/devices/' + id);
    modal(
        d.name,
        d.model,
        `<div class="detail-hero"><img src="${esc(imageUrl(d.image_url))}" alt="${esc(d.name)}">${badge(
            unitStatus(d, staff() ? 'BORROWED' : '无可用')
        )}</div><div class="detail-meta"><span>设备编号：${esc(d.code)}</span><span>类别：${esc(
            d.category_name
        )}</span><span>实验室：${esc(d.lab_name)}</span><span>位置：${esc(
            d.location
        )}</span></div><p class="detail-text">${esc(d.description)}</p><div>${d.tags
            .map((t) => `<span class="tag">${esc(t)}</span>`)
            .join(
                ''
            )}</div><h3 class="section-title" style="margin-top:23px;font-size:13px">已安排时段</h3>${
            d.upcoming.length
                ? d.upcoming
                      .map(
                          (r) =>
                              `<div class="time-slot">${fmt(r.start_at)} — ${fmt(
                                  r.end_at
                              )} &nbsp; ${badge(reservationStatus(r))}</div>`
                      )
                      .join('')
                : '<div class="note">暂无已批准的后续预约，可选择合适的时段。</div>'
        }`,
        `<button class="btn btn-secondary" data-action="close">关闭</button><button class="btn btn-primary ${staff()&&!admin()?"hidden":""}" data-action="reserve" data-id="${id}" ${
            d.status !== 'AVAILABLE' ? 'disabled' : ''
        }>预约这台设备 ${icon('arrow')}</button>`
    );
}
