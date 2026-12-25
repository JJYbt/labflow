import { state } from '../../../state.js';
import { api } from '../../../services/api.js';
import { icon } from '../../../components/icon.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';

export function catalogPanel() {
    const { labs, categories } = state.refs;
    return `<section class="panel catalog-panel">
        <div class="panel-title"><h2 class="section-title">实验室与设备</h2>
        <button class="text-btn" data-nav="devices">设备资源 →</button></div>
        <div class="catalog-stats">${labs.length} 间实验室　·　${categories.length} 个分类　·　${state.dashboard.totalDevices} 台设备</div>
        <div class="catalog-buttons">
            <button class="btn btn-secondary" data-action="add-lab">${icon('plus')}添加实验室</button>
            <button class="btn btn-secondary" data-action="add-category">${icon('plus')}添加分类</button>
            <button class="btn btn-primary" data-action="add-device">${icon('plus')}添加设备</button>
        </div></section>`;
}

export function addCatalogEntry(isLab, onSaved) {
    const label = isLab ? '实验室' : '设备分类';
    formModal('添加' + label, isLab ? '创建后可在用户与权限中为老师分配管理范围。' : '',
        `<div class="field"><label for="entry-name">${label}名称</label>
          <input id="entry-name" name="name" required maxlength="${isLab ? 80 : 50}"></div>
          ${isLab ? '<div class="field"><label for="entry-location">所在位置</label><input id="entry-location" name="location" placeholder="楼栋及房间号" required maxlength="100"></div>' : ''}`,
        '确认添加', async fd => {
            const body = { name: fd.get('name').trim() };
            if (isLab) body.location = fd.get('location').trim();
            if (!body.name || (isLab && !body.location)) throw new Error('请完整填写必填信息');
            const entry = await api(isLab ? '/laboratories' : '/categories', {method:'POST', body});
            state.refs[isLab ? 'labs' : 'categories'].push(entry);
            state[isLab ? 'newLabId' : 'newCategoryId'] = entry.id;
            toast(label + '已添加');
        }, onSaved);
}

export function loanSummary(late, current) {
    return `<section class="panel">
        <div class="panel-title"><h2 class="section-title">借用概况</h2>
        <button class="text-btn" data-nav="loans">全部借还记录 →</button></div>
        <table class="loan-summary"><thead><tr><th>借用状态</th><th>记录数</th></tr></thead>
        <tbody><tr><td>逾期未还</td><td><button class="text-btn" data-action="loan-scope" data-scope="OVERDUE">${late} 条</button></td></tr>
        <tr><td>当前借用</td><td><button class="text-btn" data-action="loan-scope" data-scope="CURRENT">${current} 条</button></td></tr></tbody></table>
        </section>`;
}
