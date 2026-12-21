import { paths } from '../assets/icons.js';

export const icon = (name, cls = '') =>
    `<svg class="icon ${cls}" viewBox="0 0 24 24" aria-hidden="true"><path d="${
        paths[name] || paths.box
    }"/></svg>`;
