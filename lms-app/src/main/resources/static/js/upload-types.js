// Отбор выбранных файлов по списку из атрибута accept. Окончательно типы проверяет сервер.
const UploadTypes = {
    accepted(input) {
        const allowed = input.accept.split(',');
        const files = Array.from(input.files);
        const isAllowed = file => allowed.some(extension => file.name.toLowerCase().endsWith(extension));
        const rejected = files.filter(file => !isAllowed(file));

        const error = document.getElementById('fileTypeError');
        error.textContent = `Не добавлены, такой тип не принимается: ${rejected.map(file => file.name).join(', ')}. `
            + 'Если файл нужен, приложите его в архиве.';
        error.hidden = rejected.length === 0;
        return files.filter(isAllowed);
    }
};
