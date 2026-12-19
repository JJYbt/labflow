import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { dialog } from '../../components/dialog.js';
import { showLogin } from './components/login-form.js';
export { account } from './components/account-dialog.js';
export { showLogin };
export { demoLogin, restoreSession } from './session.js';

export async function logout(app, loadWorkspace) {
    await api('/auth/logout', { method: 'POST' });
    state.token = '';
    state.user = null;
    sessionStorage.removeItem('labflow-token');
    dialog.close();
    showLogin(app, loadWorkspace);
}
