import { api } from '../services/api.js';
import { admin, staff, state } from '../state.js';
import { metrics } from './overview.js';
import { badge } from '../components/badge.js';
import { empty, intro, pages } from '../components/page.js';
import { esc } from '../utils/escape.js';
import { fmt } from '../utils/date.js';
import { formModal, modal } from '../components/dialog.js';
import { icon } from '../components/icon.js';
import { labels } from '../constants/labels.js';
import { toast } from '../components/toast.js';

const favorites = () =>
    new Set(JSON.parse(localStorage.getItem('labflow-favorites-' + state.user?.username) || '[]'));

function deviceCard(d, i = 0) {
    const saved = favorites().has(d.id);
    return `<article class="device-card" style="animation-delay:${
        i * 0.045
    }s"><div class="device-visual"><img src="${esc(d.image_url)}" alt="${esc(
        d.name
    )}" loading="lazy">${badge(d.status)}<button class="icon-button favorite ${
        saved ? 'saved' : ''
    }" data-action="favorite" data-id="${d.id}" aria-label="${saved ? '取消收藏' : '收藏'}${esc(
        d.name
    )}" aria-pressed="${saved}">${icon(
        'heart'
    )}</button></div><div class="device-body"><div class="device-kicker"><span>${esc(
        d.category_name
    )} · ${esc(d.code)}</span>${
        staff()
            ? `<button class="icon-button" data-action="edit-device" data-id="${
                  d.id
              }" aria-label="编辑${esc(d.name)}">${icon('edit')}</button>`
            : ''
    }</div><h3 class="device-name">${esc(d.name)}</h3><div class="device-model">${esc(
        d.model
    )}</div><div class="device-location">${icon('pin')}${esc(d.lab_name)} · ${esc(
        d.location.split(' ').at(-1)
    )}</div><div class="device-actions"><button class="btn btn-primary" data-action="reserve" data-id="${
        d.id
    }" ${d.status === 'MAINTENANCE' ? 'disabled' : ''}>${
        d.status === 'MAINTENANCE'
            ? '维护中，暂不可预约'
            : d.status === 'BORROWED'
            ? '预约其他时段'
            : '预约设备'
    } ${icon('arrow', 'arrow')}</button><button class="detail-btn" data-action="detail" data-id="${
        d.id
    }" aria-label="查看${esc(d.name)}详情">${icon('info')}</button></div></div></article>`;
}

function devicesPage(data) {
    return (
        intro('好设备，让灵感发生。', '探索实验室资源，为你的下一次实验找到合适的设备。') +
        metrics() +
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">设备资源 <span class="sub-count">${
            state.dashboard.totalDevices
        } 台设备</span></h2>${
            staff()
                ? `<button class="btn btn-primary" data-action="add-device">${icon(
                      'plus'
                  )}添加设备</button>`
                : `<button class="btn btn-secondary" data-action="guide">${icon(
                      'info'
                  )}借用指南</button>`
        }</div><div class="filter-bar"><div class="tabs" aria-label="设备类别">${[
            { id: 0, name: '全部设备' },
            ...state.refs.categories,
        ]
            .map(
                (c) =>
                    `<button class="tab ${
                        state.category === c.id ? 'active' : ''
                    }" data-action="category" data-id="${c.id}">${esc(c.name)}</button>`
            )
            .join(
                ''
            )}</div><div class="filter-tools"><select class="select" id="device-status" aria-label="设备状态"><option value="ALL">全部状态</option>${[
            'AVAILABLE',
            'BORROWED',
            'MAINTENANCE',
        ]
            .map(
                (s) =>
                    `<option value="${s}" ${state.status === s ? 'selected' : ''}>${
                        labels[s]
                    }</option>`
            )
            .join('')}</select><div class="view-switch"><button class="${
            state.view === 'grid' ? 'active' : ''
        }" data-action="view" data-view="grid" aria-label="卡片视图">${icon(
            'grid'
        )}</button><button class="${
            state.view === 'list' ? 'active' : ''
        }" data-action="view" data-view="list" aria-label="列表视图">${icon(
            'list'
        )}</button></div></div></div>${
            state.search
                ? `<div class="search-hint">“${esc(
                      state.search
                  )}” 的搜索结果 <button class="text-btn" data-action="clear-search">清除搜索</button></div>`
                : ''
        }${
            data.items.length
                ? `<div class="device-grid ${state.view === 'list' ? 'list-view' : ''}">${data.items
                      .map(deviceCard)
                      .join('')}</div>`
                : empty('没有找到匹配的设备', '试着更换关键词、设备类别或状态。')
        } ${pages(data.total, state.page, 6, 'devices')}</section>`
    );
}

export async function loadDevices() {
    const query = new URLSearchParams({
        search: state.search,
        category: state.category,
        status: state.status,
        page: state.page,
        size: 6,
    });
    const data = await api('/devices?' + query);
    state.lastDevices = data.items;
    return devicesPage(data);
}

export function toggleFavorite(id, button) {
    const saved = favorites();
    saved.has(id) ? saved.delete(id) : saved.add(id);
    localStorage.setItem('labflow-favorites-' + state.user.username, JSON.stringify([...saved]));
    button.classList.toggle('saved', saved.has(id));
    button.setAttribute('aria-pressed', String(saved.has(id)));
    toast(saved.has(id) ? '已收藏设备' : '已取消收藏');
}

export async function detail(id) {
    const d = await api('/devices/' + id);
    modal(
        d.name,
        d.model,
        `<div class="detail-hero"><img src="${esc(d.image_url)}" alt="${esc(d.name)}">${badge(
            d.status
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
                              )} &nbsp; ${badge(r.status)}</div>`
                      )
                      .join('')
                : '<div class="note">暂无已批准的后续预约，可选择合适的时段。</div>'
        }`,
        `<button class="btn btn-secondary" data-action="close">关闭</button><button class="btn btn-primary" data-action="reserve" data-id="${id}" ${
            d.status === 'MAINTENANCE' ? 'disabled' : ''
        }>预约这台设备 ${icon('arrow')}</button>`
    );
}

export async function editDevice(id, onSaved) {
    const d = id ? await api('/devices/' + id) : null;
    let imageId = null;
    const options = (items, current) =>
        items
            .map(
                (x) =>
                    `<option value="${x.id}" ${x.id === current ? 'selected' : ''}>${esc(
                        x.name
                    )}</option>`
            )
            .join('');
    formModal(
        id ? '编辑设备' : '添加设备',
        '完善设备信息，让共享资源更容易被找到。',
        `<div class="field-row"><div class="field"><label for="name">设备名称</label><input id="name" name="name" value="${esc(
            d?.name || ''
        )}" required maxlength="100"></div><div class="field"><label for="code">设备编号</label><input id="code" name="code" value="${esc(
            d?.code || 'LF-'
        )}" required maxlength="30"></div></div><div class="field"><label for="model">型号 / 规格</label><input id="model" name="model" value="${esc(
            d?.model || ''
        )}" required maxlength="100"></div><div class="field-row"><div class="field"><label for="categoryId">设备类别</label><select id="categoryId" name="categoryId">${options(
            state.refs.categories,
            d?.category_id
        )}</select></div><div class="field"><label for="labId">所属实验室</label><select id="labId" name="labId">${options(
            state.refs.labs.filter((l) => admin() || l.id === state.user.labId),
            d?.lab_id
        )}</select></div></div><div class="field"><label for="description">设备介绍</label><textarea id="description" name="description" maxlength="1000">${esc(
            d?.description || ''
        )}</textarea></div><div class="field"><span>设备标签</span><div>${state.refs.tags
            .map(
                (t) =>
                    `<label class="checkbox-row" style="display:inline-flex;margin-right:12px"><input type="checkbox" name="tags" value="${
                        t.id
                    }" ${d?.tags?.includes(t.name) ? 'checked' : ''}>${esc(t.name)}</label>`
            )
            .join('')}</div></div><div class="upload-box"><img id="upload-preview" src="${esc(
            d?.image_url || '/assets/oscilloscope.svg'
        )}" alt="设备图片预览"><label>上传图片 · PNG / JPEG · 最大 5 MB<input id="device-image" type="file" accept="image/png,image/jpeg"><span id="upload-status"></span></label></div>`,
        id ? '保存修改' : '添加设备',
        async (fd) => {
            if (document.querySelector('#device-image').dataset.uploading === 'true')
                throw new Error('图片仍在上传，请稍候');
            await api('/devices' + (id ? '/' + id : ''), {
                method: id ? 'PUT' : 'POST',
                body: {
                    name: fd.get('name'),
                    code: fd.get('code'),
                    model: fd.get('model'),
                    categoryId: Number(fd.get('categoryId')),
                    labId: Number(fd.get('labId')),
                    description: fd.get('description'),
                    imageId,
                    tagIds: fd.getAll('tags').map(Number),
                },
            });
            toast(id ? '设备信息已更新' : '新设备已添加');
        },
        onSaved
    );
    document.querySelector('#device-image').onchange = async (e) => {
        const file = e.target.files[0];
        if (!file) return;
        const status = document.querySelector('#upload-status');
        e.target.dataset.uploading = 'true';
        status.textContent = '正在上传并生成缩略图…';
        try {
            const fd = new FormData();
            fd.append('file', file);
            const result = await api('/uploads', { method: 'POST', body: fd });
            imageId = result.id;
            document.querySelector('#upload-preview').src = result.thumbnailUrl;
            status.textContent = '图片已上传，缩略图已生成';
        } catch (err) {
            status.textContent = err.message;
            e.target.value = '';
        } finally {
            e.target.dataset.uploading = 'false';
        }
    };
}
