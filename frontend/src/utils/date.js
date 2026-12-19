export const fmt = (s, mode = 'full') => {
    if (!s) return '—';
    const d = new Date(s);
    return d
        .toLocaleString(
            'zh-CN',
            mode === 'date'
                ? { month: '2-digit', day: '2-digit' }
                : mode === 'time'
                ? { hour: '2-digit', minute: '2-digit', hour12: false }
                : {
                      month: '2-digit',
                      day: '2-digit',
                      hour: '2-digit',
                      minute: '2-digit',
                      hour12: false,
                  }
        )
        .replace(/\//g, '.');
};
