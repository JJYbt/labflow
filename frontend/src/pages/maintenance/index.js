import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { maintenancePage } from './components/maintenance-board.js';
export { addMaintenance } from './components/create-order-dialog.js';
export { maintenanceAction } from './components/order-action-dialog.js';
export { showReport } from './components/report-dialog.js';

export async function loadMaintenance() {
    state.maintenance = await api('/maintenance');
    return maintenancePage();
}
