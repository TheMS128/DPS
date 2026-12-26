function filterList(input) {
    const filter = input.value.toLowerCase();
    const container = document.querySelector('.student-list-container');
    if (!container) return;

    const items = container.querySelectorAll('.student-item');
    let hasVisible = false;

    items.forEach(item => {
        const text = item.textContent.toLowerCase();
        if (text.includes(filter)) { item.style.display = ""; hasVisible = true; } else { item.style.display = "none"; }
    });

    const noRes = container.querySelector('.no-results');
    if(noRes) noRes.style.display = hasVisible ? "none" : "block";
}

PageActions.register({filterList});
