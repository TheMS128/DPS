function filterStats() {
    const input = document.getElementById("statsSearchInput");
    const filter = input.value.toLowerCase();
    const table = document.getElementById("statsTable");
    const rows = table.getElementsByClassName("stats-row");
    let hasVisible = false;

    for (let i = 0; i < rows.length; i++) {
        const nameCell = rows[i].getElementsByTagName("td")[0];
        const groupCell = rows[i].getElementsByTagName("td")[1];

        if (nameCell && groupCell) {
            const nameText = nameCell.textContent || nameCell.innerText;
            const groupText = groupCell.textContent || groupCell.innerText;

            if (nameText.toLowerCase().indexOf(filter) > -1 || groupText.toLowerCase().indexOf(filter) > -1) {
                rows[i].style.display = "";
                hasVisible = true;
            } else {
                rows[i].style.display = "none";
            }
        }
    }

    const noDataMsg = document.getElementById("noStatsFound");
    if (noDataMsg) {
        noDataMsg.style.display = hasVisible ? "none" : "block";
    }
}

function resetSearch() {
    const input = document.getElementById("statsSearchInput");
    input.value = "";
    filterStats();
}

PageActions.register({filterStats, resetSearch});
