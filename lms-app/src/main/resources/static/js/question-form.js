// Форма вопроса: показывает поля выбранного вида и управляет списком вариантов ответа.
(() => {
    const MIN_OPTIONS = 2;
    const typeSelect = document.getElementById('questionType');
    const container = document.getElementById('answersContainer');
    const rows = () => [...container.querySelectorAll('.answer-row')];

    // Отключённые поля браузер не проверяет и не отправляет.
    function showFieldsOfType() {
        document.querySelectorAll('[data-question-types]').forEach(block => {
            const active = block.dataset.questionTypes.split(' ').includes(typeSelect.value);
            block.hidden = !active;
            block.disabled = !active;
        });
    }

    function keepSingleCorrect(preferred) {
        if (typeSelect.value !== 'SINGLE') {
            return;
        }
        const checked = [...container.querySelectorAll('.correct-checkbox:checked')];
        const kept = preferred ?? checked[0];
        checked.filter(box => box !== kept).forEach(box => box.checked = false);
    }

    function refreshRows() {
        rows().forEach((row, index) => {
            row.querySelector('.correct-checkbox').name = `answers[${index}].correct`;
            row.querySelector('.option-text').name = `answers[${index}].text`;
            row.querySelector('.remove-answer').disabled = rows().length <= MIN_OPTIONS;
        });
    }

    function addRow() {
        const row = document.createElement('div');
        row.className = 'input-group mb-2 answer-row';
        row.innerHTML = `
            <div class="input-group-text bg-white">
                <input class="form-check-input mt-0 correct-checkbox" type="checkbox" value="true"
                       title="Отметить как правильный">
            </div>
            <input type="text" class="form-control option-text" required>
            <button type="button" class="btn btn-outline-danger remove-answer" title="Удалить вариант">
                <i class="ei ei-x-lg"></i>
            </button>`;
        container.appendChild(row);
    }

    typeSelect.addEventListener('change', () => {
        showFieldsOfType();
        keepSingleCorrect();
    });
    container.addEventListener('change', event => {
        if (event.target.matches('.correct-checkbox:checked')) {
            keepSingleCorrect(event.target);
        }
    });
    container.addEventListener('click', event => {
        const button = event.target.closest('.remove-answer');
        if (button) {
            button.closest('.answer-row').remove();
            refreshRows();
        }
    });
    document.getElementById('addAnswerBtn').addEventListener('click', () => {
        addRow();
        refreshRows();
    });

    while (rows().length < MIN_OPTIONS) {
        addRow();
    }
    refreshRows();
    showFieldsOfType();
})();
