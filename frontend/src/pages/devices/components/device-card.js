import { imageUrl } from '../../../services/api.js';
import { staff, state } from '../../../state.js';
import { badge } from '../../../components/badge.js';
import { esc } from '../../../utils/escape.js';
import { icon } from '../../../components/icon.js';
import { toast } from '../../../components/toast.js';

const favorites = () =>
    new Set(JSON.parse(localStorage.getItem('labflow-favorites-' + state.user?.username) || '[]'));

export function deviceCard(d, i = 0) {
    const saved = favorites().has(d.id);
    return `<article class="device-card" style="animation-delay:${
        i * 0.045
    }s"><div class="device-visual"><img src="${esc(imageUrl(d.image_url))}" alt="${esc(
        d.name
    )}" loading="lazy">${badge(d.status==='BORROWED'?'无可用':d.status)}<button class="icon-button favorite ${
        saved ? 'saved' : ''
    }" data-action="favorite" data-id="${d.id}" aria-label="${saved ? '取消收藏' : '收藏'}${esc(
        d.name
    )}" aria-pressed="${saved}">${icon(
        'heart'
    )}</button></div><div class="device-body"><div class="device-kicker"><span>${esc(
        d.category_name
    )} · ${d.units.length>1?"多台设备":esc(d.code)}</span>${
        staff()
            ? `<button class="icon-button" data-action="edit-device" data-id="${
                  d.id
              }" aria-label="编辑${esc(d.name)}">${icon('edit')}</button>`
            : ''
    }</div><h3 class="device-name">${esc(d.name)}</h3><div class="device-model">${esc(
        d.model
    )}</div><div class="device-location">${icon('pin')}${esc(d.lab_name)} · ${esc(
        d.location.split(' ').at(-1)
    )}</div><button class="stock" data-action="units" data-id="${d.id}">剩余 ${d.free}/${d.units.length} 台 · 查看编号 ↗</button><div class="device-actions"><button class="btn btn-primary" data-action="${d.units.length>1?"units":"reserve"}" data-id="${
        d.id
    }" ${d.status !== 'AVAILABLE' ? 'disabled' : ''}>${
        d.status === 'MAINTENANCE'
            ? '维护中，暂不可预约'
            : d.status === 'BORROWED'
            ? '无可用'
            : d.units.length>1?'选台预约':'预约设备'
    } ${icon('arrow', 'arrow')}</button><button class="detail-btn" data-action="detail" data-id="${
        d.id
    }" aria-label="查看${esc(d.name)}详情">${icon('info')}</button></div></div></article>`;
}

export function toggleFavorite(id, button) {
    const saved = favorites();
    saved.has(id) ? saved.delete(id) : saved.add(id);
    localStorage.setItem('labflow-favorites-' + state.user.username, JSON.stringify([...saved]));
    button.classList.toggle('saved', saved.has(id));
    button.setAttribute('aria-pressed', String(saved.has(id)));
    toast(saved.has(id) ? '已收藏设备' : '已取消收藏');
}
