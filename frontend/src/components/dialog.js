import { icon } from './icon.js';
import { esc } from '../utils/escape.js';

export const dialog = document.querySelector('#dialog');

export function modal(title, subtitle, body, footer = '') {
    dialog.innerHTML = `<div class="modal-header"><div><h2 id="dialog-title">${esc(title)}</h2>${
        subtitle ? `<p>${esc(subtitle)}</p>` : ''
    }</div><button class="icon-button" data-action="close" aria-label="关闭弹窗">${icon(
        'close'
    )}</button></div><div class="modal-body">${body}</div>${
        footer ? `<div class="modal-footer">${footer}</div>` : ''
    }`;
    if (!dialog.open) dialog.showModal();
}

export function formModal(title, subtitle, body, label, onSubmit, onSaved) {
    modal(
        title,
        subtitle,
        `<form id="modal-form">${body}<div id="form-error" class="inline-error hidden" role="alert"></div></form>`,
        `<button class="btn btn-secondary" data-action="close">取消</button><button class="btn btn-primary" type="submit" form="modal-form">${icon(
            'check'
        )}${esc(label)}</button>`
    );
    document.querySelector('#modal-form').onsubmit = async (e) => {
        e.preventDefault();
        const btn = dialog.querySelector('[type=submit]'),
            old = btn.innerHTML;
        btn.disabled = true;
        btn.innerHTML = '<span class="loader"></span> 正在保存';
        const error = document.querySelector('#form-error');
        error.classList.add('hidden');
        try {
            await onSubmit(new FormData(e.target));
            dialog.close();
            await onSaved();
        } catch (err) {
            error.textContent = err.message;
            error.classList.remove('hidden');
        } finally {
            btn.disabled = false;
            btn.innerHTML = old;
        }
    };
}

dialog.addEventListener('click', (e) => {
    if (e.target === dialog) {
        const r = dialog.getBoundingClientRect();
        if (e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom)
            dialog.close();
    }
});
