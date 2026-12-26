document.addEventListener('DOMContentLoaded', function() {
    const addBtn = document.getElementById('customAddFileBtn');
    const hiddenInput = document.getElementById('hiddenFileInput');
    const fileList = document.getElementById('unifiedFileList');
    const emptyState = document.getElementById('emptyState');

    const dt = new DataTransfer();

    addBtn.addEventListener('click', () => hiddenInput.click());

    hiddenInput.addEventListener('change', function() {
        for (let i = 0; i < this.files.length; i++) {
            dt.items.add(this.files[i]);
        }
        updateUI();
    });

    function updateUI() {
        hiddenInput.files = dt.files;
        document.querySelectorAll('.new-file-item').forEach(el => el.remove());

        if (dt.files.length > 0) {
            emptyState.style.display = 'none';
        } else {
            emptyState.style.display = 'block';
        }

        Array.from(dt.files).forEach((file, index) => {
            const name = file.name.toLowerCase();
            const isOutdated = name.endsWith('.doc') || name.endsWith('.ppt') || name.endsWith('.xls');

            const li = document.createElement('li');
            li.className = 'list-group-item d-flex justify-content-between align-items-center new-file-item bg-light';

            const nameDiv = document.createElement('div');
            nameDiv.className = 'text-truncate me-3';

            let innerHtml = `<i class="ei ei-paperclip text-primary me-2"></i> <span class="fw-medium text-dark"></span>`;

            if (isOutdated) {
                innerHtml += ` <small class="text-danger ms-2"><i class="ei ei-exclamation-triangle"></i> Устаревший формат</small>`;
            }

            nameDiv.innerHTML = innerHtml;
            // Имя файла выбирает пользователь, поэтому оно вставляется как текст, а не как разметка.
            nameDiv.querySelector('.fw-medium').textContent = file.name;

            const actionsDiv = document.createElement('div');
            actionsDiv.className = 'd-flex gap-2';

            const delBtn = document.createElement('button');
            delBtn.type = 'button';
            delBtn.className = 'btn btn-sm btn-outline-danger border-0';
            delBtn.innerHTML = '<i class="ei ei-trash fs-5"></i>';
            delBtn.title = 'Удалить файл';
            delBtn.onclick = function() { removeNewFile(index); };

            actionsDiv.appendChild(delBtn);

            li.appendChild(nameDiv);
            li.appendChild(actionsDiv);
            fileList.appendChild(li);
        });
    }

    function removeNewFile(indexToRemove) {
        const newDt = new DataTransfer();
        Array.from(dt.files).forEach((file, index) => {
            if (index !== indexToRemove) newDt.items.add(file);
        });
        dt.items.clear();
        Array.from(newDt.files).forEach(f => dt.items.add(f));
        updateUI();
    }
});
