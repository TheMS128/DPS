// Сохраняет ответы на сервере по ходу теста. Отправляются только изменённые вопросы:
// вторая вкладка с тем же тестом не затрёт ответы, которые в ней не трогали.
(() => {
    const SAVE_DELAY = 1500;
    const RETRY_DELAY = 5000;
    const REQUEST_TIMEOUT = 15000;
    const PING_INTERVAL = 5 * 60 * 1000;

    const form = document.getElementById('testForm');
    const status = document.getElementById('saveStatus');
    const changed = new Set();
    let timer = null;
    let saving = false;
    let stopped = false;

    form.addEventListener('input', event => {
        changed.add(event.target.closest('.question-container').dataset.index);
        schedule(SAVE_DELAY);
    });

    // Вкладку закрывают или сворачивают: ждать паузы уже нельзя.
    document.addEventListener('visibilitychange', () => {
        if (document.visibilityState === 'hidden') {
            save(true);
        }
    });
    window.addEventListener('pagehide', () => save(true));

    // Пустой запрос продлевает сеанс, пока студент думает. Без лимита времени он продлевался бы бесконечно.
    if (form.dataset.secondsLeft !== undefined) {
        setInterval(() => send([], false).catch(() => {}), PING_INTERVAL);
    }

    function schedule(delay) {
        if (timer === null && !saving && !stopped) {
            timer = setTimeout(() => save(false), delay);
        }
    }

    async function save(leaving) {
        clearTimeout(timer);
        timer = null;
        if (changed.size === 0 || stopped || (saving && !leaving)) {
            return;
        }
        const questions = [...changed];
        changed.clear();
        saving = true;
        let delay = SAVE_DELAY;
        try {
            handle(await send(questions, leaving));
        } catch {
            questions.forEach(question => changed.add(question));
            delay = RETRY_DELAY;
            show('Нет связи с сервером, последние ответы не сохранены. Пробуем ещё раз.', true);
        }
        saving = false;
        if (changed.size > 0) {
            schedule(delay);
        }
    }

    function send(questions, leaving) {
        const all = [...new FormData(form)];
        const fields = all.filter(([name]) => !name.startsWith('answers[')
            || questions.some(question => name.startsWith(`answers[${question}].`)));
        return fetch(form.dataset.saveUrl, {
            method: 'POST',
            body: new URLSearchParams(fields),
            redirect: 'manual',
            keepalive: leaving,
            signal: AbortSignal.timeout(REQUEST_TIMEOUT)
        });
    }

    function handle(response) {
        if (response.status === 204) {
            const time = new Date().toLocaleTimeString('ru', {hour: '2-digit', minute: '2-digit'});
            show(`Ответы сохранены в ${time}`, false);
        } else if (response.status === 409) {
            stopped = true;
            show('Попытка уже завершена, новые ответы не принимаются.', true);
        } else if (response.type === 'opaqueredirect' || response.status === 403) {
            // Повторять бесполезно: после нового входа у страницы останется старый CSRF-токен.
            stopped = true;
            show('Сеанс завершён, последние ответы не сохранены. Скопируйте их, войдите снова и откройте тест.', true);
        } else {
            throw new Error(`Код ответа ${response.status}`);
        }
    }

    function show(text, problem) {
        status.textContent = text;
        status.classList.toggle('text-muted', !problem);
        status.classList.toggle('text-danger', problem);
        status.classList.toggle('border-danger', problem);
    }
})();
