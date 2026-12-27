/**
 * Адреса страниц на React. Отсюда их берут маршруты, ссылки и vite.config.ts, а на сервере — FrontendController.
 */
export const PAGES = {
  subjects: '/subjects',
  course: '/subjects/details/:id',
} as const

/** Подходит к адресу любой страницы на React: вместо параметров вроде :id стоят числа. */
export const REACT_PAGE = `(?:${Object.values(PAGES)
  .map((path) => path.replace(/:\w+/g, '\\d+'))
  .join('|')})/?`

export const coursePath = (id: number) => PAGES.course.replace(':id', String(id))
