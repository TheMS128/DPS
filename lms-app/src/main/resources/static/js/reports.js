function toggleStudentInputs(_, type) {
    document.getElementById('groupSelectBlock').style.display = type === 'GROUP' ? 'block' : 'none';
    document.getElementById('studentSelectBlock').style.display = type === 'SELECTED' ? 'block' : 'none';
}
function toggleTeacherInputs(_, type) {
    document.getElementById('teacherSelectBlock').style.display = type === 'SELECTED' ? 'block' : 'none';
}

function filterList(inputElement, containerSelector) {
    const filter = inputElement.value.toLowerCase();
    const container = document.querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');
    let hasVisibleItems = false;

    items.forEach(item => {
        const text = item.querySelector('.item-name').innerText.toLowerCase();
        if (text.includes(filter)) {
            item.style.display = "";
            hasVisibleItems = true;
        } else {
            item.style.display = "none";
        }
    });

    const noRes = container.querySelector('.no-results');
    if (noRes) noRes.style.display = hasVisibleItems ? "none" : "block";

    const parentBlock = container.parentElement;
    const selectAllCb = parentBlock.querySelector('input[id^="selectAll"]');
    if (selectAllCb) selectAllCb.checked = false;
}

function toggleAllVisible(selectAllCheckbox, containerSelector) {
    const container = document.querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');

    items.forEach(item => {
        if (item.style.display !== "none") {
            const checkbox = item.querySelector('.item-checkbox');
            if (checkbox) { checkbox.checked = selectAllCheckbox.checked; }
        }
    });
}

// Команды меню «Отчёты» открывают страницу сразу с окном параметров нужного отчёта.
function openReportFromHash() {
    const modalId = {'#students': 'studentReportModal', '#teachers': 'teacherReportModal'}[location.hash];
    if (modalId) bootstrap.Modal.getOrCreateInstance(document.getElementById(modalId)).show();
}
window.addEventListener('load', openReportFromHash);
window.addEventListener('hashchange', openReportFromHash);
document.querySelectorAll('.modal').forEach(modal => modal.addEventListener('hidden.bs.modal',
    () => history.replaceState(null, '', location.pathname)));

// Окно закрывается с задержкой, чтобы форма успела отправиться.
function hideModal(_, id) {
    setTimeout(() => bootstrap.Modal.getInstance(document.getElementById(id)).hide(), 500);
}

PageActions.register({toggleStudentInputs, toggleTeacherInputs, filterList, toggleAllVisible, hideModal});
