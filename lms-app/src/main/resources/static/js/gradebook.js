function filterGradebook() {
    const filterValue = document.getElementById("groupFilter").value;
    const rows = document.getElementsByClassName("grade-row");

    for (let i = 0; i < rows.length; i++) {
        const rowGroup = rows[i].getAttribute("data-group");
        if (filterValue === "ALL" || filterValue === rowGroup) {
            rows[i].style.display = "";
        } else {
            rows[i].style.display = "none";
        }
    }
}

PageActions.register({filterGradebook});
