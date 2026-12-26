function filterList(inputElement, containerSelector = inputElement.dataset.target) {
    const filter = inputElement.value.toLowerCase();
    const container = inputElement.closest('.dropdown-menu').querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');
    let hasVisible = false;

    items.forEach(item => {
        const text = item.querySelector('label').innerText.toLowerCase();
        if (text.includes(filter)) { item.style.display = ""; hasVisible = true; } else { item.style.display = "none"; }
    });

    const noRes = container.querySelector('.no-results');
    if (noRes) noRes.style.display = hasVisible ? "none" : "block";
}

function toggleAllVisible(sourceCheckbox, containerSelector = sourceCheckbox.dataset.target) {
    const container = sourceCheckbox.closest('.dropdown-menu').querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');

    items.forEach(item => {
        if (item.style.display !== "none") {
            item.querySelector('.item-checkbox').checked = sourceCheckbox.checked;
        }
    });
}

PageActions.register({filterList, toggleAllVisible});
