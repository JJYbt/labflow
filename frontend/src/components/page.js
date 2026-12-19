import { icon } from './icon.js';
import { esc } from '../utils/escape.js';

export function intro(title, description, eyebrow = 'LABORATORY RESOURCE CENTER') {
    return `<div class="page-intro"><div><div class="eyebrow">${esc(eyebrow)}</div><h1>${esc(
        title
    )}</h1><p>${esc(
        description
    )}</p></div><div class="live-badge"><span class="live-dot"></span>设备状态实时同步</div></div>`;
}

export function empty(title = '暂无记录', description = '新的记录会在这里显示。', button = '') {
    return `<div class="empty">${icon('leaf')}<h3>${esc(title)}</h3><p>${esc(
        description
    )}</p>${button}</div>`;
}

export function pages(total, page, size, kind) {
    const count = Math.max(1, Math.ceil(total / size));
    const start = Math.max(0, Math.min(page - 2, count - 5));
    const numbers = Array.from({ length: Math.min(5, count) }, (_, i) => i + start);
    return `<div class="pagination"><span>共 ${total} 条记录${
        total ? `，当前显示 ${page * size + 1}–${Math.min(total, (page + 1) * size)} 条` : ''
    }</span><div class="pages"><button class="page-button" data-action="page" data-kind="${kind}" data-page="${
        page - 1
    }" ${page === 0 ? 'disabled' : ''} aria-label="上一页">‹</button>${numbers
        .map(
            (n) =>
                `<button class="page-button ${
                    n === page ? 'active' : ''
                }" data-action="page" data-kind="${kind}" data-page="${n}" aria-label="第 ${
                    n + 1
                } 页" ${n === page ? 'aria-current="page"' : ''}>${n + 1}</button>`
        )
        .join('')}<button class="page-button" data-action="page" data-kind="${kind}" data-page="${
        page + 1
    }" ${page >= count - 1 ? 'disabled' : ''} aria-label="下一页">›</button></div></div>`;
}
