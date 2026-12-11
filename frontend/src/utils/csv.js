import { toast } from '../components/toast.js';

export function csv(filename, rows) {
    const safe = (v) => {
        let s = String(v ?? '');
        if (/^[=+@\-\t\r]/.test(s)) s = "'" + s;
        return '"' + s.replace(/"/g, '""') + '"';
    };
    const data = '\ufeff' + rows.map((row) => row.map(safe).join(',')).join('\r\n');
    const url = URL.createObjectURL(new Blob([data], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
    toast('数据已导出');
}
