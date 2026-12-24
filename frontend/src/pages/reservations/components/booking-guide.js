import { modal } from '../../../components/dialog.js';
import { icon } from '../../../components/icon.js';

export function guide() {
    modal(
        '设备借用指南',
        '把准备交给流程，把精力留给实验。',
        `${[
            ['寻找设备', '按类别、型号或设备状态筛选，查看设备详情与已占用时段。'],
            ['提交预约', '填写实验用途和使用时间，等待实验室管理员审批。'],
            ['办理借出', '预约通过后，可在开始前 1 小时内联系管理员完成设备交接。'],
            ['归还验收', '未逾期可自助归还。逾期后请交由设备所属实验室管理员验收，发现异常时转入维修。'],
        ]
            .map(
                ([t, d], i) =>
                    `<div class="guide-step"><span>${
                        i + 1
                    }</span><div><strong>${t}</strong>${d}</div></div>`
            )
            .join('')}`,
        `<button class="btn btn-primary" data-action="close">了解，开始探索 ${icon(
            'arrow'
        )}</button>`
    );
}
