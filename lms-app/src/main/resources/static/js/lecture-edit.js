function deleteAttachment(_, fileId) {
    if(confirm('Удалить этот файл? Это действие нельзя отменить.')) {
        document.getElementById('deleteFileId').value = fileId;
        document.getElementById('deleteFileForm').submit();
    }
}

document.addEventListener('DOMContentLoaded', function() {
    const addBtn = document.getElementById('customAddFileBtn');
    const hiddenInput = document.getElementById('hiddenFileInput');
    const fileList = document.getElementById('unifiedFileList');
    const emptyState = document.getElementById('emptyState');
    const warningBox = document.getElementById('outdatedWarning');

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

        const hasExisting = document.querySelectorAll('.existing-file-item').length > 0;
        if (dt.files.length > 0 || hasExisting) {
            emptyState.style.display = 'none';
        } else {
            emptyState.style.display = 'block';
        }

        let hasOutdated = false;

        Array.from(dt.files).forEach((file, index) => {
            const name = file.name.toLowerCase();
            if(name.endsWith('.doc') || name.endsWith('.ppt') || name.endsWith('.xls')) {
                hasOutdated = true;
            }

            const li = document.createElement('li');
            li.className = 'list-group-item d-flex justify-content-between align-items-center new-file-item border-success border-opacity-50 bg-success bg-opacity-10';

            const nameDiv = document.createElement('div');
            nameDiv.className = 'text-truncate me-3';
            nameDiv.innerHTML = `<i class="ei ei-file-earmark-plus text-success me-2"></i> <span class="fw-medium text-dark"></span> <span class="badge bg-success ms-2" style="font-size:0.65rem;">К загрузке</span>`;
            // Имя файла выбирает пользователь, поэтому оно вставляется как текст, а не как разметка.
            nameDiv.querySelector('.fw-medium').textContent = file.name;

            const delBtn = document.createElement('button');
            delBtn.type = 'button';
            delBtn.className = 'btn btn-sm btn-outline-danger border-0';
            delBtn.innerHTML = '<i class="ei ei-x-lg"></i>';
            delBtn.title = 'Отменить загрузку';
            delBtn.onclick = function() { removeNewFile(index); };

            li.appendChild(nameDiv);
            li.appendChild(delBtn);
            fileList.appendChild(li);
        });

        warningBox.style.display = hasOutdated ? 'block' : 'none';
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

    document.getElementById('editLectureForm').addEventListener('submit', function (e) {
        const statusPublished = document.getElementById('statusPublished');
        const hasExistingFiles = document.querySelectorAll('.list-group-item').length > 0 && document.querySelectorAll('.existing-file-item, .new-file-item').length > 0;
        const warningBoxNoFile = document.getElementById('fileMissingWarning');

        if (statusPublished.checked) {
            if (!hasExistingFiles) {
                e.preventDefault();
                warningBoxNoFile.style.display = 'block';
            } else {
                warningBoxNoFile.style.display = 'none';
            }
        }
    });
});

PageActions.register({deleteAttachment});
