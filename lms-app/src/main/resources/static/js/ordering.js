// Вопрос на порядок: кнопки перемещают элемент. Скрытые поля идут в порядке элементов на странице.
document.querySelectorAll('[data-ordering]').forEach(list => {
    function refresh() {
        const items = [...list.children];
        items.forEach((item, index) => {
            item.querySelector('[data-position]').textContent = `${index + 1}.`;
            item.querySelector('[data-move="up"]').disabled = index === 0;
            item.querySelector('[data-move="down"]').disabled = index === items.length - 1;
        });
    }

    list.addEventListener('click', event => {
        const button = event.target.closest('[data-move]');
        if (!button) {
            return;
        }
        const item = button.closest('li');
        if (button.dataset.move === 'up') {
            item.previousElementSibling.before(item);
        } else {
            item.nextElementSibling.after(item);
        }
        refresh();
        // Кнопки не поля ввода: о новом порядке сообщаем сами, чтобы он сохранился.
        list.dispatchEvent(new Event('input', {bubbles: true}));
        // После перемещения фокус теряется, а у крайнего элемента кнопка отключена.
        (button.disabled ? item.querySelector('[data-move]:not(:disabled)') : button).focus();
    });
    refresh();
});
