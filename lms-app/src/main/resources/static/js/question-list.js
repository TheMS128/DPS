function filterQuestions() {
    const input = document.getElementById("questionSearchInput");
    const filter = input.value.toLowerCase();
    const table = document.getElementById("questionsTable");
    const rows = table.getElementsByClassName("question-row");
    let hasVisible = false;

    for (let i = 0; i < rows.length; i++) {
        const textCell = rows[i].getElementsByTagName("td")[0];
        if (textCell) {
            const txtValue = textCell.textContent || textCell.innerText;
            if (txtValue.toLowerCase().indexOf(filter) > -1) {
                rows[i].style.display = "";
                hasVisible = true;
            } else {
                rows[i].style.display = "none";
            }
        }
    }
    const noDataMsg = document.getElementById("noQuestionsFound");
    if (noDataMsg) noDataMsg.style.display = hasVisible ? "none" : "block";
}

PageActions.register({filterQuestions});
