import { icon } from './icon.js';
import { esc } from '../utils/escape.js';

export function toast(message, error = false) {
    const el = document.createElement('div');
    el.className = 'toast' + (error ? ' error' : '');
    el.innerHTML = icon(error ? 'info' : 'check') + `<span>${esc(message)}</span>`;
    document.querySelector('#toasts').append(el);
    setTimeout(() => {
        el.classList.add('leaving');
        setTimeout(() => el.remove(), 250);
    }, 4200);
}
