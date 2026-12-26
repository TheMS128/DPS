function filterLectures() {
    const input = document.getElementById("lectureSearchInput");
    const filter = input.value.toLowerCase();
    const rows = document.querySelectorAll(".lecture-row");
    let hasVisible = false;

    rows.forEach(row => {
        const titleText = row.cells[0].innerText.toLowerCase();

        if (titleText.includes(filter)) {
            row.style.display = "";
            hasVisible = true;
        } else {
            row.style.display = "none";
        }
    });

    const noDataMsg = document.getElementById("noLecturesFound");
    if (noDataMsg) {
        noDataMsg.style.display = hasVisible ? "none" : "block";
    }
}

function resetFilter() {
    const input = document.getElementById("lectureSearchInput");
    input.value = "";
    filterLectures();
}

PageActions.register({filterLectures, resetFilter});
