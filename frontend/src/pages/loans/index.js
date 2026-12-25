import { api } from '../../services/api.js';
import { loanHistory } from './components/history.js';
import { state, admin } from '../../state.js';
import { loansPage } from './components/loan-list.js';
export { returnLoan } from './components/return-dialog.js';

export function queryLoans() {
    return api(admin() ? `/loans/history?page=${state.loanPage}&scope=${state.loanScope}` : '/loans');
}

export function renderLoans(data) {
    if (admin()) {
        state.loanPage = data.page;
        return loanHistory(data);
    }
    state.loans = data;
    return loansPage();
}

export async function loadLoans() {
    return renderLoans(await queryLoans());
}
