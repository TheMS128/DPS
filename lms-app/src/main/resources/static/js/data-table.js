$(document).ready(function() {
    $('.data-table').each(function() {
        const $table = $(this);
        const $tbody = $table.find('tbody');

        let rowsPerPage = parseInt(localStorage.getItem('eduRowsPerPage')) || 10;
        let currentPage = 1;

        $table.find('thead th').not('.no-sort').addClass('sortable').attr('title', 'Нажмите для сортировки');

        function renderTable() {
            const $allRows = $tbody.find('tr:not(.empty-row)');
            const rowCount = $allRows.length;
            const pageCount = Math.ceil(rowCount / rowsPerPage) || 1;
            if (currentPage > pageCount) currentPage = pageCount;

            const start = (currentPage - 1) * rowsPerPage;
            const end = start + rowsPerPage;

            $allRows.hide().slice(start, end).show();

            let $pager = $table.next('.table-pager');
            if ($pager.length === 0) {
                $pager = $(`
                    <div class="table-pager d-flex justify-content-between align-items-center mt-3">
                        <div class="d-flex align-items-center">
                            <select class="form-select form-select-sm me-2 rows-per-page-select" style="width: 70px; cursor: pointer;">
                                <option value="5">5</option>
                                <option value="10">10</option>
                                <option value="25">25</option>
                            </select>
                            <div class="text-muted small page-info"></div>
                        </div>
                        <ul class="pagination pagination-sm mb-0"></ul>
                    </div>
                `);
                $table.after($pager);

                $pager.find('.rows-per-page-select').val(rowsPerPage).change(function() {
                    rowsPerPage = parseInt($(this).val());
                    localStorage.setItem('eduRowsPerPage', rowsPerPage);
                    currentPage = 1;
                    renderTable();
                });
            }

            if (rowCount === 0) {
                $pager.find('.page-info').text('');
                $pager.find('.pagination').empty();
                return;
            }

            $pager.find('.page-info').text(`Записи с ${start + 1} по ${Math.min(end, rowCount)} из ${rowCount}`);
            const $ul = $pager.find('.pagination').empty();

            for (let i = 1; i <= pageCount; i++) {
                const $li = $(`<li class="page-item ${i === currentPage ? 'active' : ''}"><a class="page-link" href="#">${i}</a></li>`);
                $li.click(function(event) { event.preventDefault(); currentPage = i; renderTable(); });
                $ul.append($li);
            }
        }

        $table.find('th.sortable').click(function() {
            const index = $(this).index();
            const isAsc = !$(this).hasClass('asc');

            $table.find('th.sortable').removeClass('asc desc');
            $(this).addClass(isAsc ? 'asc' : 'desc');

            const $allRows = $tbody.find('tr:not(.empty-row)');
            const rowsArr = $allRows.toArray();

            rowsArr.sort(function(a, b) {
                const valA = $(a).find('td').eq(index).text().trim();
                const valB = $(b).find('td').eq(index).text().trim();

                return isAsc
                    ? valA.localeCompare(valB, 'ru', { numeric: true, sensitivity: 'base' })
                    : valB.localeCompare(valA, 'ru', { numeric: true, sensitivity: 'base' });
            });

            $tbody.append(rowsArr);
            renderTable();
        });

        renderTable();
    });
});
