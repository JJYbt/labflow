import { profileRole, state } from '../../../state.js';
import { modal } from '../../../components/dialog.js';
import { icon } from '../../../components/icon.js';
import { esc } from '../../../utils/escape.js';

export function account() {
    const lab = state.refs.labs.find(item => item.id === state.user.labId);
    modal(
        '我的账号',
        state.user.name + ' · ' + profileRole(),
        '<div class="note">登录账号　' + esc(state.user.username) +
            (lab ? '<br>所属实验室　' + esc(lab.name) : '') + '</div>',
        '<button class="btn btn-secondary" data-action="logout">' + icon('logout') + '退出登录</button>'
    );
}
