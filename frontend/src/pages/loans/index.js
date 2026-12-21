import { api } from '../../services/api.js';
import { state } from '../../state.js';
import { loansPage } from './components/loan-list.js';
export { returnLoan } from './components/return-dialog.js';

export async function loadLoans() {
    state.loans = await api('/loans');
    return loansPage();
}
