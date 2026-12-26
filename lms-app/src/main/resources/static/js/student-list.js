function filterGroups(inputElement) {
    const searchTerms = inputElement.value.toLowerCase().split(" ").filter(t => t.length > 0);
    const container = inputElement.closest('form').querySelector('.group-list-container');
    const items = container.querySelectorAll('.group-item');
    let hasVisibleItems = false;

    items.forEach(item => {
        const label = item.querySelector('label').innerText.toLowerCase();
        const isMatch = searchTerms.every(term => label.includes(term));

        if (isMatch || item.querySelector('input').value === "") {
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
}

PageActions.register({filterGroups});
