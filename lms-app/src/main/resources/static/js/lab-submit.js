// Отправка лабораторной: файлы можно добавлять по частям и убирать до отправки.
(() => {
    const form = document.getElementById('labSubmitForm');
    if (!form) {
        return;
    }
    const input = document.getElementById('labFiles');
    const list = document.getElementById('labFileList');
    const error = document.getElementById('labFilesError');
    let files = [];

    function refresh() {
        const transfer = new DataTransfer();
        files.forEach(file => transfer.items.add(file));
        input.files = transfer.files;

        list.replaceChildren(...files.map(file => {
            const row = document.createElement('li');
            row.className = 'list-group-item d-flex justify-content-between align-items-center';
            const name = document.createElement('span');
            name.className = 'text-truncate me-2';
            name.textContent = file.name;
            const remove = document.createElement('button');
            remove.type = 'button';
            remove.className = 'btn-close';
            remove.ariaLabel = `Убрать файл ${file.name}`;
            remove.addEventListener('click', () => {
                files = files.filter(other => other !== file);
                refresh();
            });
            row.append(name, remove);
            return row;
        }));
        error.hidden = true;
    }

    document.getElementById('labAddFiles').addEventListener('click', () => input.click());
    input.addEventListener('change', () => {
        files.push(...UploadTypes.accepted(input));
        refresh();
    });
    form.addEventListener('submit', event => {
        if (files.length === 0) {
            event.preventDefault();
            error.hidden = false;
        }
    });
})();
