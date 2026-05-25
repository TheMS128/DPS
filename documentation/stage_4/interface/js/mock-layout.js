document.addEventListener("DOMContentLoaded", function() {
    if (!document.querySelector('link[href*="bootstrap.min.css"]')) {
        let link = document.createElement('link');
        link.rel = 'stylesheet';
        link.href = 'https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/css/bootstrap.min.css';
        document.head.appendChild(link);
    }

    if (!document.querySelector('link[href*="bootstrap-icons.css"]')) {
        let iconLink = document.createElement('link');
        iconLink.rel = 'stylesheet';
        iconLink.href = 'https://cdn.jsdelivr.net/npm/bootstrap-icons@1.11.1/font/bootstrap-icons.css';
        document.head.appendChild(iconLink);
    }

    if (!document.querySelector('script[src*="bootstrap.bundle.min.js"]')) {
        let script = document.createElement('script');
        script.src = 'https://cdn.jsdelivr.net/npm/bootstrap@5.3.2/dist/js/bootstrap.bundle.min.js';
        document.body.appendChild(script);
    }

    const navbarHTML = `
    <nav class="navbar navbar-expand-lg navbar-light bg-white shadow-sm py-3 mb-4">
        <div class="container">
            <a class="navbar-brand text-primary fw-bold" href="index.html">
                <i class="bi bi-mortarboard-fill me-2"></i>EduSystem (Mock)
            </a>
            <button class="navbar-toggler" type="button" data-bs-toggle="collapse" data-bs-target="#navbarMock">
                <span class="navbar-toggler-icon"></span>
            </button>
            <div class="collapse navbar-collapse justify-content-between" id="navbarMock">
                <ul class="navbar-nav ms-lg-4">
                    <li class="nav-item"><a class="nav-link" href="index.html">Главная</a></li>
                    <li class="nav-item"><a class="nav-link" href="manage-subjects.html">Все курсы</a></li>
                    <li class="nav-item"><a class="nav-link text-danger" href="manage-students.html">Админка</a></li>
                </ul>
                <div class="d-flex align-items-center mt-3 mt-lg-0">
                    <span class="me-3 fw-bold">Иванов И.И.</span>
                    <a href="login.html" class="btn btn-outline-danger btn-sm rounded-pill">Выйти</a>
                </div>
            </div>
        </div>
    </nav>`;

    document.body.insertAdjacentHTML('afterbegin', navbarHTML);
});