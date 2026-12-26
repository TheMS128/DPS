document.addEventListener("DOMContentLoaded", function() {
    const subjectTypeSelect = document.getElementById('subjectType');
    const assessmentTypeSelect = document.getElementById('assessmentType');
    const examOption = document.getElementById('examOption');

    function updateAssessmentOptions() {
        if (subjectTypeSelect.value !== 'STANDARD') {
            examOption.style.display = 'none';
            if (assessmentTypeSelect.value === 'EXAM') {
                assessmentTypeSelect.value = 'DIFF_CREDIT';
            }
        } else {
            examOption.style.display = 'block';
        }
    }

    subjectTypeSelect.addEventListener('change', updateAssessmentOptions);
    updateAssessmentOptions();
});

function filterList(input, containerSelector) {
    const filter = input.value.toLowerCase();
    const container = input.closest('.dropdown-menu').querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');
    let hasVisible = false;
    items.forEach(item => {
        const text = item.querySelector('label').innerText.toLowerCase();
        if (text.includes(filter)) { item.style.display = ""; hasVisible = true; } else { item.style.display = "none"; }
    });
    const noRes = container.querySelector('.no-results');
    if (noRes) noRes.style.display = hasVisible ? "none" : "block";
}

function toggleAllVisible(sourceCheckbox, containerSelector, btnId, inputName, textSuffix) {
    const container = sourceCheckbox.closest('.dropdown-menu').querySelector(containerSelector);
    const items = container.querySelectorAll('.list-item');
    items.forEach(item => {
        if (item.style.display !== "none") {
            item.querySelector('.item-checkbox').checked = sourceCheckbox.checked;
        }
    });
    updateLabel(btnId, inputName, textSuffix);
}

function updateLabel(btnId, inputName, textSuffix) {
    const count = document.querySelectorAll(`input[name="${inputName}"]:checked`).length;
    const btn = document.getElementById(btnId);
    if (count > 0) {
        btn.innerText = `Выбрано: ${count} ${textSuffix}`;
        btn.classList.add("text-primary", "fw-bold");
    } else {
        btn.innerText = `-- Выберите ${textSuffix} --`;
        btn.classList.remove("text-primary", "fw-bold");
    }
}

PageActions.register({filterList, toggleAllVisible, updateLabel: (_, ...args) => updateLabel(...args)});
