import { staff, state } from '../../../state.js';
import { empty, pages } from '../../../components/page.js';
import { esc } from '../../../utils/escape.js';
import { icon } from '../../../components/icon.js';
import { labels } from '../../../constants/labels.js';
import { deviceCard } from './device-card.js';
import { metrics } from '../../../components/device-metrics.js';

export function devicesPage(data) {
    return (
        metrics(state.inventory) +
        `<section class="workspace"><div class="workspace-title"><h2 class="section-title">设备资源 <span class="sub-count">${
            state.inventory.length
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
                        s==='BORROWED'?'无可用':labels[s]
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
