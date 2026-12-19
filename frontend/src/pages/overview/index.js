import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { overviewPage } from './components/dashboard.js';
export { showNotifications } from './components/activity-list.js';

export async function loadOverview() {
    state.dashboard = await api('/dashboard');
    return overviewPage();
}
