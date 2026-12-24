// Форма вопроса: показывает поля выбранного вида и управляет списками строк (варианты, пары).
(() => {
    const typeSelect = document.getElementById('questionType');

    // Отключённые поля браузер не проверяет и не отправляет.
    function showFieldsOfType() {
        document.querySelectorAll('[data-question-types]').forEach(block => {
            const active = block.dataset.questionTypes.split(' ').includes(typeSelect.value);
            block.hidden = !active;
            block.disabled = !active;
        });
    }

    // Список строк: data-rows — имя поля формы, data-min-rows — минимум строк, <template> — образец строки.
    function setUpRows(list) {
        const template = list.querySelector('template');
        const minimum = Number(list.dataset.minRows);
        const rows = () => [...list.querySelectorAll('[data-row]')];

        function refresh() {
            rows().forEach((row, index) => {
                row.querySelectorAll('[data-field]').forEach(input => {
                    input.name = `${list.dataset.rows}[${index}].${input.dataset.field}`;
                });
                row.querySelector('[data-remove-row]').disabled = rows().length <= minimum;
            });
        }

        function add() {
            list.insertBefore(template.content.cloneNode(true), template);
        }

        list.addEventListener('click', event => {
            const button = event.target.closest('[data-remove-row]');
            if (button) {
                button.closest('[data-row]').remove();
                refresh();
            }
        });
        list.parentElement.querySelector('[data-add-row]').addEventListener('click', () => {
            add();
            refresh();
        });
        while (rows().length < minimum) {
            add();
        }
        refresh();
    }

    // У вопроса с одним ответом отмечен только один вариант.
    function keepSingleCorrect(preferred) {
        if (typeSelect.value !== 'SINGLE') {
            return;
        }
        const checked = [...document.querySelectorAll('.correct-checkbox:checked')];
        const kept = preferred ?? checked[0];
        checked.filter(box => box !== kept).forEach(box => box.checked = false);
    }

    typeSelect.addEventListener('change', () => {
        showFieldsOfType();
        keepSingleCorrect();
    });
    document.addEventListener('change', event => {
        if (event.target.matches('.correct-checkbox:checked')) {
            keepSingleCorrect(event.target);
        }
    });

    document.querySelectorAll('[data-rows]').forEach(setUpRows);
    showFieldsOfType();
})();
