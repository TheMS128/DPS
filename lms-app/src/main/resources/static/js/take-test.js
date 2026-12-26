document.querySelectorAll('.single-radio').forEach(radio => {
    radio.addEventListener('change', function() {
        const parentContainer = this.closest('.question-container');
        if(parentContainer) {
            parentContainer.querySelectorAll('.single-radio').forEach(otherRadio => {
                if(otherRadio !== this) {
                    otherRadio.checked = false;
                }
            });
        }
    });
});

const secondsLeft = document.getElementById('testForm').dataset.secondsLeft;
if (secondsLeft !== undefined) {
    // Отсчёт от остатка, который прислал сервер: часы студента могут идти неверно.
    const endTime = Date.now() + secondsLeft * 1000;

    const timerElement = document.getElementById('timeRemaining');
    const form = document.getElementById('testForm');

    function updateTimer() {
        const diff = endTime - Date.now();

        if (diff <= 0) {
            timerElement.innerText = "00:00";
            clearInterval(timerInterval);
            // Без alert: он задержал бы отправку, пока студент не нажмёт «ОК».
            form.submit();
            return;
        }

        const hours = Math.floor(diff / (1000 * 60 * 60));
        const minutes = Math.floor((diff % (1000 * 60 * 60)) / (1000 * 60));
        const seconds = Math.floor((diff % (1000 * 60)) / 1000);

        let timeString = "";
        if (hours > 0) timeString += (hours < 10 ? "0" : "") + hours + ":";
        timeString += (minutes < 10 ? "0" : "") + minutes + ":" + (seconds < 10 ? "0" : "") + seconds;

        timerElement.innerText = timeString;
        if (diff < 60000) timerElement.parentElement.classList.add("text-danger", "blink");
    }
    const timerInterval = setInterval(updateTimer, 1000);
    updateTimer();
}
