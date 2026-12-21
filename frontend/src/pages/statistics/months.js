export function months() {
    return Array.from({ length: 6 }, (_, i) => {
        const date = new Date(Date.now()+8*3600000);
        date.setUTCDate(1);
        date.setUTCMonth(date.getUTCMonth() - 5 + i);
        return {
            key: date.toISOString().slice(0,7),
            yr: date.getUTCFullYear(),
            mo: date.getUTCMonth() + 1,
            label: `${date.getUTCMonth() + 1}月`,
        };
    });
}
