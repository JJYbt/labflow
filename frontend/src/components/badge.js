import { labels } from '../constants/labels.js';
import { esc } from '../utils/escape.js';

export const badge = (s) => `<span class="status ${esc(s)}">${esc(labels[s] || s)}</span>`;
