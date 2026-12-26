function filterGroupsInForm(inputElement) {
    const searchTerms = inputElement.value.toLowerCase().split(" ").filter(t => t.length > 0);
    const container = inputElement.closest('.dropdown-menu').querySelector('.group-list-container');
    const items = container.querySelectorAll('.group-item');
    let hasVisibleItems = false;
    items.forEach(item => {
        const label = item.querySelector('label').innerText.toLowerCase();
        const isMatch = searchTerms.every(term => label.includes(term));
        if (isMatch || (inputElement.value === "" && item.querySelector('input').value === "")) {
            item.style.display = "";
            hasVisibleItems = true;
        } else {
            item.style.display = "none";
        }
    });
    const noResultsMsg = container.querySelector('.no-results');
    if (noResultsMsg) noResultsMsg.style.display = hasVisibleItems ? "none" : "block";
}

function updateDropdownLabel(radioInput, text = radioInput.dataset.name) {
    document.getElementById('groupDropdownBtn').innerText = text;
}

PageActions.register({filterGroupsInForm, updateDropdownLabel});
