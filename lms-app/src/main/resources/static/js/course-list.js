function filterGroupsList(input) {
    const filter = input.value.toLowerCase();
    const container = input.closest('.dropdown-menu').querySelector('.group-list-container');
    const items = container.querySelectorAll('.list-item');
    let hasVisibleItems = false;
    items.forEach(item => {
        const text = item.querySelector('.group-name').innerText.toLowerCase();
        if (text.includes(filter)) { item.style.display = ""; hasVisibleItems = true; } else { item.style.display = "none"; }
    });
    const noRes = container.querySelector('.no-results');
    if (noRes) noRes.style.display = hasVisibleItems ? "none" : "block";
    const selectAllCb = input.closest('.dropdown-menu').querySelector('input[id^="selectAllGroups"]');
    if (selectAllCb) selectAllCb.checked = false;
}

function toggleAllVisible(selectAllCheckbox) {
    const container = selectAllCheckbox.closest('.dropdown-menu').querySelector('.group-list-container');
    const items = container.querySelectorAll('.list-item');
    items.forEach(item => {
        if (item.style.display !== "none") {
            const checkbox = item.querySelector('.item-checkbox');
            if (checkbox) { checkbox.checked = selectAllCheckbox.checked; }
        }
    });
}

// Команда меню «Доступ групп…» открывает панель курса с раскрытым списком групп.
window.addEventListener('load', function () {
    if (location.hash === '#groups') {
        bootstrap.Dropdown.getOrCreateInstance(document.getElementById('groupsDropdownBtn')).show();
    }
});

PageActions.register({filterGroupsList, toggleAllVisible});
