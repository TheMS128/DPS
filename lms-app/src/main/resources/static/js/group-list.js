function filterStudents(inputElement) {
    const searchTerms = inputElement.value.toLowerCase().split(" ").filter(t => t.length > 0);
    const container = inputElement.closest('form').querySelector('.student-list-container');
    const items = container.querySelectorAll('.student-item');
    let hasVisibleItems = false;
    items.forEach(item => {
        const label = item.querySelector('label').innerText.toLowerCase();
        const isMatch = searchTerms.every(term => label.includes(term));
        if (isMatch) { item.style.display = ""; hasVisibleItems = true; } else { item.style.display = "none"; }
    });
    const noResultsMsg = container.querySelector('.no-results');
    if (noResultsMsg) { noResultsMsg.style.display = hasVisibleItems ? "none" : "block"; }
    const selectAllCb = inputElement.closest('form').querySelector('input[id^="selectAll_"]');
    if(selectAllCb) selectAllCb.checked = false;
}

function toggleVisibleStudents(selectAllCheckbox) {
    const form = selectAllCheckbox.closest('form');
    const container = form.querySelector('.student-list-container');
    const items = container.querySelectorAll('.student-item');
    items.forEach(item => {
        if (item.style.display !== "none") {
            const checkbox = item.querySelector('.student-checkbox');
            if (checkbox) { checkbox.checked = selectAllCheckbox.checked; }
        }
    });
}

PageActions.register({filterStudents, toggleVisibleStudents});
