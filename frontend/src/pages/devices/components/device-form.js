import { api, imageUrl } from '../../../services/api.js';
import { admin, state } from '../../../state.js';
import { esc } from '../../../utils/escape.js';
import { formModal } from '../../../components/dialog.js';
import { toast } from '../../../components/toast.js';

export async function editDevice(id, onSaved) {
    if (!state.refs.labs.length || !state.refs.categories.length) {
        toast('请先在工作台添加' + (!state.refs.labs.length ? '实验室' : '设备分类'), true);
        return;
    }
    const d = id ? await api('/devices/' + id) : null;
    let imageId = null;
    const options = (items, current) =>
        items
            .map(
                (x) =>
                    `<option value="${x.id}" ${x.id === current ? 'selected' : ''}>${esc(x.location ? x.name + " · " + x.location : x.name)}</option>`
            )
            .join('');
    formModal(
        id ? '编辑设备' : '添加设备',
        '完善设备信息，让共享资源更容易被找到。',
        `<div class="field-row"><div class="field"><label for="name">设备名称</label><input id="name" name="name" value="${esc(
            d?.name || ''
        )}" required maxlength="100"></div><div class="field"><label for="code">设备编号</label><input id="code" name="code" value="${esc(
            d?.code || 'LF-'
        )}" required maxlength="30"></div></div><div class="field"><label for="model">型号 / 规格</label><input id="model" name="model" value="${esc(
            d?.model || ''
        )}" required maxlength="100"></div><div class="field-row"><div class="field"><label for="categoryId">设备类别</label><select id="categoryId" name="categoryId">${options(
            state.refs.categories,
            d?.category_id ?? state.newCategoryId
        )}</select></div><div class="field"><label for="labId">所属实验室</label><select id="labId" name="labId">${options(
            state.refs.labs.filter((l) => admin() || l.id === state.user.labId),
            d?.lab_id ?? state.newLabId
        )}</select></div></div><div class="field"><label for="description">设备介绍</label><textarea id="description" name="description" maxlength="1000">${esc(
            d?.description || ''
        )}</textarea></div><div class="field"><span>设备标签</span><div>${state.refs.tags
            .map(
                (t) =>
                    `<label class="checkbox-row" style="display:inline-flex;margin-right:12px"><input type="checkbox" name="tags" value="${
                        t.id
                    }" ${d?.tags?.includes(t.name) ? 'checked' : ''}>${esc(t.name)}</label>`
            )
            .join('')}</div></div><div class="upload-box"><img id="upload-preview" src="${esc(
            imageUrl(d?.image_url) || '/assets/oscilloscope.svg'
        )}" alt="设备图片预览"><label>上传图片 · PNG / JPEG · 最大 5 MB<input id="device-image" type="file" accept="image/png,image/jpeg"><span id="upload-status"></span></label></div>`,
        id ? '保存修改' : '添加设备',
        async (fd) => {
            if (document.querySelector('#device-image').dataset.uploading === 'true')
                throw new Error('图片仍在上传，请稍候');
            await api('/devices' + (id ? '/' + id : ''), {
                method: id ? 'PUT' : 'POST',
                body: {
                    name: fd.get('name'),
                    code: fd.get('code'),
                    model: fd.get('model'),
                    categoryId: Number(fd.get('categoryId')),
                    labId: Number(fd.get('labId')),
                    description: fd.get('description'),
                    imageId,
                    tagIds: fd.getAll('tags').map(Number),
                },
            });
            toast(id ? '设备信息已更新' : '新设备已添加');
        },
        onSaved
    );
    document.querySelector('#device-image').onchange = async (e) => {
        const file = e.target.files[0];
        if (!file) return;
        const status = document.querySelector('#upload-status');
        e.target.dataset.uploading = 'true';
        status.textContent = '正在上传并生成缩略图…';
        try {
            const fd = new FormData();
            fd.append('file', file);
            const result = await api('/uploads', { method: 'POST', body: fd });
            imageId = result.id;
            document.querySelector('#upload-preview').src = imageUrl(result.thumbnailUrl);
            status.textContent = '图片已上传，缩略图已生成';
        } catch (err) {
            status.textContent = err.message;
            e.target.value = '';
        } finally {
            e.target.dataset.uploading = 'false';
        }
    };
}
