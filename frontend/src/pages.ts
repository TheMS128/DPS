/**
 * Адреса страниц на React. Отсюда их берут маршруты, ссылки и vite.config.ts, а на сервере — FrontendController.
 */
export const PAGES = {
  subjects: '/subjects',
  course: '/subjects/details/:id',
  lab: '/subjects/lab',
  labReview: '/labs/:id/submissions',
  test: '/subjects/start-test',
  attempt: '/subjects/take-test',
  testResult: '/subjects/test-result',
} as const

/** Подходит к адресу любой страницы на React, в том числе с параметрами после «?»: вместо :id стоят числа. */
export const REACT_PAGE = `(?:${Object.values(PAGES)
  .map((path) => path.replace(/:\w+/g, '\\d+'))
  .join('|')})/?(?:\\?.*)?`

export const coursePath = (id: number) => PAGES.course.replace(':id', String(id))

export const labPath = (id: number) => `${PAGES.lab}?id=${id}`

export const labReviewPath = (id: number) => PAGES.labReview.replace(':id', String(id))

export const testPath = (id: number) => `${PAGES.test}?testId=${id}`

export const attemptPath = (testId: number) => `${PAGES.attempt}?testId=${testId}`

export const testResultPath = (attemptId: number) => `${PAGES.testResult}?attemptId=${attemptId}`
