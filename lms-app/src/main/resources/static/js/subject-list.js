function filterList(inputElement, containerSelector = inputElement.dataset.target) {
    const searchTerms = inputElement.value.toLowerCase().split(" ").filter(t => t.length > 0);
    const dropdownMenu = inputElement.closest('.dropdown-menu');
    const container = dropdownMenu.querySelector(containerSelector);

    if (!container) return;

    const items = container.querySelectorAll('.list-item');
    let hasVisibleItems = false;

    items.forEach(item => {
        const label = item.querySelector('label').innerText.toLowerCase();
        const isMatch = searchTerms.every(term => label.includes(term));

        if (isMatch) {
            item.style.display = "";
            hasVisibleItems = true;
        } else {
            item.style.display = "none";
        }
    });

    const noResultsMsg = container.querySelector('.no-results');
    if (noResultsMsg) {
        noResultsMsg.style.display = hasVisibleItems ? "none" : "block";
    }

    const selectAllCb = dropdownMenu.querySelector('input[type="checkbox"][id^="selectAll"]');
    if (selectAllCb) selectAllCb.checked = false;
}

function toggleAllVisible(selectAllCheckbox, containerSelector = selectAllCheckbox.dataset.target) {
    const dropdownMenu = selectAllCheckbox.closest('.dropdown-menu');
    const container = dropdownMenu.querySelector(containerSelector);

    if (!container) return;

    const items = container.querySelectorAll('.list-item');

    items.forEach(item => {
        if (item.style.display !== "none") {
            const checkbox = item.querySelector('.item-checkbox');
            if (checkbox) {
                checkbox.checked = selectAllCheckbox.checked;
            }
        }
    });
}

PageActions.register({filterList, toggleAllVisible});
