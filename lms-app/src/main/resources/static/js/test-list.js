function filterTests() {
    const input = document.getElementById("testSearchInput");
    const filter = input.value.toLowerCase();
    const table = document.getElementById("testsTable");
    const rows = table.getElementsByClassName("test-row");
    let hasVisible = false;

    for (let i = 0; i < rows.length; i++) {
        const titleCell = rows[i].getElementsByTagName("td")[0];
        if (titleCell) {
            const txtValue = titleCell.textContent || titleCell.innerText;
            if (txtValue.toLowerCase().indexOf(filter) > -1) {
                rows[i].style.display = "";
                hasVisible = true;
            } else {
                rows[i].style.display = "none";
            }
        }
    }

    const noDataMsg = document.getElementById("noTestsFound");
    if (noDataMsg) {
        noDataMsg.style.display = hasVisible ? "none" : "block";
    }
}

function resetFilter() {
    const input = document.getElementById("testSearchInput");
    input.value = "";
    filterTests();
}

PageActions.register({filterTests, resetFilter});
