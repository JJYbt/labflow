import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { usersPage } from './components/user-list.js';
export { createUserModal } from './components/create-user-dialog.js';
export { roleModal } from './components/edit-roles-dialog.js';

export async function loadUsers() {
    state.users = await api('/users');
    return usersPage();
}
