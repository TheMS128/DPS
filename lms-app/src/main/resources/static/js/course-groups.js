function filterGroups(input) {
    const filter = input.value.toLowerCase();
    const list = document.getElementById('groupsList');
    const items = list.querySelectorAll('.group-item');
    let hasVisible = false;

    items.forEach(item => {
        const text = item.querySelector('.group-name').innerText.toLowerCase();
        if (text.includes(filter)) {
            item.style.display = "";
            hasVisible = true;
        } else {
            item.style.display = "none";
        }
    });

    const noRes = list.querySelector('.no-results');
    if (noRes) noRes.style.display = hasVisible ? "none" : "block";
}

PageActions.register({filterGroups});
