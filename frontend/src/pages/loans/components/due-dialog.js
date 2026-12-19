import { formModal } from '../../../components/dialog.js';
import { api } from '../../../services/api.js';
import { state } from '../../../state.js';

export function changeDue(id,onSaved){
    const loan=state.loans.find(l=>l.reservation_id===id);
    formModal('改约归还时间','总时长最多 7 天，不能与其他已批准预约冲突。',
        `<div class="field"><label>应还时间（北京时间）</label>
        <input type="datetime-local" step="1" name="due" value="${loan.due_at}" required></div>`,
        '保存',fd=>api(`/reservations/${id}/due`,{method:'POST',body:{dueAt:fd.get('due')}}),onSaved);
}
