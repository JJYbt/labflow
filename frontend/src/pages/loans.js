import { api } from '../services/api.js';
import { staff, state } from '../state.js';
import { badge } from '../components/badge.js';
import { empty, intro } from '../components/page.js';
import { esc } from '../utils/escape.js';
import { fmt } from '../utils/date.js';
import { formModal } from '../components/dialog.js';
import { icon } from '../components/icon.js';
import { toast } from '../components/toast.js';

function loansPage() {
    return (
        intro(
            '借出与归还，每一步都有记录。',
            '查看正在使用的设备，及时归还，让下一次探索顺利接续。',
            'BORROWING & RETURNS'
        ) +
        `<div class="loan-grid">${state.loans
            .map((l) => {
                const minutes = Math.floor((new Date(l.due_at) - Date.now()) / 60000);
                return `<article class="loan-card"><div class="table-device"><img src="${esc(
                    l.image_url
                )}" alt="${esc(l.device_name)}"><div><strong>${esc(
                    l.device_name
                )}</strong><small>${esc(l.device_code)} · ${esc(
                    l.lab_name
                )}</small></div></div><dl><div><dt>借用人</dt><dd>${esc(
                    l.user_name
                )}</dd></div><div><dt>借出时间</dt><dd>${fmt(
                    l.borrowed_at
                )}</dd></div><div><dt>应归还时间</dt><dd>${fmt(
                    l.due_at
                )}</dd></div><div><dt>当前状态</dt><dd>${
                    minutes < 0
                        ? `已逾期 ${Math.ceil(-minutes / 60)} 小时`
                        : `约 ${Math.max(1, Math.ceil(minutes / 60))} 小时后归还`
                }</dd></div></dl><div class="loan-bottom">${badge(
                    minutes < 0 ? 'RESCHEDULE_REQUIRED' : 'BORROWED'
                )}${
                    staff()
                        ? `<button class="btn btn-primary" data-action="return-loan" data-id="${
                              l.reservation_id
                          }">${icon('check')}归还验收</button>`
                        : `<span class="tag">请联系管理员办理归还</span>`
                }</div></article>`;
            })
            .join('')}</div>${
            !state.loans.length
                ? `<section class="workspace">${empty(
                      '所有设备都已妥善归还',
                      '继续探索，寻找下一次实验需要的设备。',
                      '<button class="btn btn-primary" data-nav="devices">浏览设备</button>'
                  )}</section>`
                : ''
        }<div class="note">已完成的借还记录可在「预约管理 → 已完成」中查看。</div>`
    );
}

export async function loadLoans() {
    state.loans = await api('/loans');
    return loansPage();
}

export function returnLoan(id, onSaved) {
    const loan = state.loans.find((item) => item.reservation_id === id);
    const checks = ['外观完整', '功能正常', '配件齐全'];
    formModal(
        '归还验收',
        loan?.device_name || '检查设备状态并完成归还。',
        `
        <div class="field"><label for="condition">验收结果</label>
            <select id="condition" name="condition"><option value="GOOD">设备完好，恢复可用</option>
                <option value="DAMAGED">发现异常，转入维修</option></select></div>
        <div class="field"><span>验收检查项</span>${checks
            .map(
                (name, i) =>
                    `<label class="checkbox-row"><input type="checkbox" name="check${i}" checked>${name}</label>`
            )
            .join('')}</div>
        <div class="field"><label for="return-note">验收备注</label>
            <textarea id="return-note" name="note" maxlength="500" placeholder="发现异常时请描述故障"></textarea></div>
        <div class="note">异常归还会创建维修工单，并把受影响的已批准预约标记为「需要改约」。</div>
    `,
        '确认归还',
        async (fd) => {
            const condition = fd.get('condition');
            const note = fd.get('note').trim();
            if (condition === 'DAMAGED' && !note) throw new Error('请描述发现的异常');
            const result = await api(`/reservations/${id}/actions`, {
                method: 'POST',
                body: {
                    action: 'return',
                    condition,
                    note,
                    checks: checks.map((name, i) => ({ name, passed: fd.has('check' + i) })),
                },
            });
            toast(
                result.maintenanceOrderId
                    ? `归还完成，已创建维修工单 #${result.maintenanceOrderId}`
                    : '归还验收完成，报告已提交保存'
            );
        },
        onSaved
    );
}
