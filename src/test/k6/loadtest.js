import http from 'k6/http';
import { check, sleep, group } from 'k6';
import { randomIntBetween, randomString } from 'https://jslib.k6.io/k6-utils/1.2.0/index.js';
import { htmlReport } from 'https://raw.githubusercontent.com/benc-uk/k6-reporter/main/dist/bundle.js';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.1/index.js';

export const options = {
    scenarios: {
        students: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '40s', target: 1000 },
                { duration: '1m', target: 1000 },
                { duration: '10s', target: 0 },
            ],
            exec: 'studentFlow',
        },
        teachers: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '20s', target: 100 },
                { duration: '1m', target: 100 },
                { duration: '10s', target: 0 },
            ],
            exec: 'teacherFlow',
        },
        deanery: {
            executor: 'ramping-vus',
            startVUs: 0,
            stages: [
                { duration: '10s', target: 10 },
                { duration: '1m', target: 10 },
            ],
            exec: 'deaneryFlow',
        },
        admin: {
            executor: 'constant-vus',
            vus: 1,
            duration: '1m40s',
            exec: 'adminFlow',
        }
    },
    thresholds: {
        http_req_duration: ['p(95)<5000'],
        http_req_failed: ['rate<0.01'],
    },
};

const BASE_URL = 'http://localhost:8080';

function login(username, password) {
    const res = http.post(`${BASE_URL}/login`, { username: username, password: password });
    check(res, { 'Login success': (r) => r.status === 200 || r.status === 302 });
}

function logout() {
    const res = http.post(`${BASE_URL}/logout`);
    check(res, { 'Logout success': (r) => r.status === 200 || r.status === 302 || r.status === 204 });
}

export function studentFlow() {
    const studentId = randomIntBetween(1, 1000);

    group('Student Full E2E Flow', function () {
        login(`loadtest_student_${studentId}@test.com`, '12345');
        sleep(randomIntBetween(2, 5));

        const dashboardRes = http.get(`${BASE_URL}/subjects`);
        check(dashboardRes, { 'Dashboard loaded': (r) => r.status === 200 });
        sleep(randomIntBetween(3, 7));

        const testRes = http.post(`${BASE_URL}/api/tests/1/submit`,
            JSON.stringify({ questionId: 1, answerOptionId: randomIntBetween(1, 4) }),
            { headers: { 'Content-Type': 'application/json' } }
        );
        check(testRes, { 'Test submitted': (r) => r.status < 400 });

        sleep(1);
        logout();
    });
}

export function teacherFlow() {
    const teacherId = randomIntBetween(1, 100);

    group('Teacher Full E2E Flow', function () {
        login(`loadtest_teacher_${teacherId}@test.com`, '12345');
        sleep(randomIntBetween(2, 4));

        const dashboardRes = http.get(`${BASE_URL}/subjects`);
        check(dashboardRes, { 'Teacher dashboard loaded': (r) => r.status === 200 });
        sleep(randomIntBetween(5, 10));

        const createTestRes = http.post(`${BASE_URL}/api/tests`,
            JSON.stringify({ title: `Stress Test ${randomString(5)}`, subjectId: 1, maxAttempts: 3 }),
            { headers: { 'Content-Type': 'application/json' } }
        );
        check(createTestRes, { 'Test created': (r) => r.status < 400 });

        sleep(1);
        logout();
    });
}

export function deaneryFlow() {
    const deaneryId = randomIntBetween(1, 10);

    group('Deanery Full E2E Flow', function () {
        login(`loadtest_deanery_${deaneryId}@test.com`, '12345');
        sleep(2);

        const reportListRes = http.get(`${BASE_URL}/reports`);
        check(reportListRes, { 'Report page loaded': (r) => r.status === 200 });
        sleep(randomIntBetween(3, 6));

        const generateRes = http.get(`${BASE_URL}/api/reports/groups/1`);
        check(generateRes, { 'Report generated': (r) => r.status === 200 });

        sleep(1);
        logout();
    });
}

export function adminFlow() {
    group('Admin Full E2E Flow', function () {
        login(`loadtest_admin@test.com`, '12345');
        sleep(2);

        const adminPageRes = http.get(`${BASE_URL}/admin/students`);
        check(adminPageRes, { 'Admin panel loaded': (r) => r.status === 200 });
        sleep(randomIntBetween(3, 5));

        const createUserRes = http.post(`${BASE_URL}/api/users`,
            JSON.stringify({ email: `new_user_${randomString(5)}@test.com`, role: 'ROLE_STUDENT' }),
            { headers: { 'Content-Type': 'application/json' } }
        );
        check(createUserRes, { 'User created by admin': (r) => r.status < 400 });

        sleep(5);
    });
}

export function handleSummary(data) {
    return {
        'loadtest_report.html': htmlReport(data),
        stdout: textSummary(data, { indent: ' ', enableColors: true }),
    };
}