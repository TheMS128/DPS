// Обработчики событий задаются атрибутами: встроенный код в разметке запрещает Content-Security-Policy.
//   data-on-click, data-on-change, data-on-keyup — имя функции, data-args — её аргументы в JSON (первым идёт сам элемент);
//   data-confirm — вопрос перед отправкой формы или нажатием, data-alert — сообщение по нажатию;
//   data-keep-open — нажатие внутри не закрывает выпадающее меню, data-back — возврат на прошлую страницу.
const PageActions = (() => {
    // Вызвать можно только то, что страница зарегистрировала сама.
    const actions = Object.assign(Object.create(null), {submitForm});

    function submitForm(field) {
        if (field.type === 'number') {
            field.value = Math.min(Math.max(field.value, field.min || -Infinity), field.max || Infinity);
        }
        field.form.submit();
    }

    function bind(selector, type, handler) {
        document.querySelectorAll(selector).forEach(element =>
            element.addEventListener(type, event => handler(element, event)));
    }

    document.addEventListener('DOMContentLoaded', () => {
        ['click', 'change', 'keyup'].forEach(type => bind(`[data-on-${type}]`, type, element =>
            actions[element.getAttribute(`data-on-${type}`)](element, ...JSON.parse(element.dataset.args || '[]'))));

        const ask = (element, event) => {
            if (!confirm(element.dataset.confirm)) {
                event.preventDefault();
            }
        };
        bind('form[data-confirm]', 'submit', ask);
        bind('button[data-confirm]', 'click', ask);
        bind('[data-alert]', 'click', element => alert(element.dataset.alert));
        bind('[data-keep-open]', 'click', (_, event) => event.stopPropagation());
        bind('[data-back]', 'click', (_, event) => {
            event.preventDefault();
            history.back();
        });
    });

    return {register: functions => Object.assign(actions, functions)};
})();
