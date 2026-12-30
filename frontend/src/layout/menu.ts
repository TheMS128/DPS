import type { Session } from '../api/client'
import { coursePath, labReviewPath, PAGES } from '../pages'

type Role = Session['role']

/** Пункт меню: ссылка, форма или вложенное меню. Без них он выключен: ему нужен открытый курс, тест или работа. */
export type MenuItem =
  | { title: string; href?: string; form?: { action: string; fields: Record<string, string> }; items?: MenuItem[] }
  | 'divider'

export interface MenuGroup {
  title: string
  items: MenuItem[]
}

/** То, что открыто на странице: от этого зависят пункты меню. */
export interface OpenItem {
  courseId?: number
  labId?: number
}

/**
 * Меню повторяет templates/fragments/layout.html: пока часть страниц на Thymeleaf, правится в двух местах.
 */
export function buildMenu(role: Role, { courseId, labId }: OpenItem): MenuGroup[] {
  const admin = role === 'ROLE_ADMIN'
  const staff = admin || role === 'ROLE_TEACHER'
  const groups: MenuGroup[] = []

  /** Страница управления открытым курсом. */
  const course = (title: string, path: string, hash = ''): MenuItem =>
    courseId === undefined ? { title } : { title, href: `/course-content${path}?subjectId=${courseId}${hash}` }
  const submenu = (title: string, items: MenuItem[]): MenuItem => (courseId === undefined ? { title } : { title, items })
  const status = (title: string, value: string): MenuItem => ({
    title,
    form: { action: '/course-content/change-subject-status', fields: { subjectId: String(courseId), status: value } },
  })

  if (staff || role === 'ROLE_STUDENT') {
    groups.push({
      title: 'Курсы',
      items: [
        admin ? { title: 'Все курсы', href: '/admin/subject/manage' } : { title: 'Мои курсы', href: PAGES.subjects },
        'divider',
        ...(staff ? [course('Панель курса', '')] : []),
        { title: 'Страница курса', href: courseId === undefined ? undefined : coursePath(courseId) },
        ...(staff
          ? ([
              'divider',
              course('Доступ групп…', '', '#groups'),
              submenu('Статус', [status('Опубликован', 'PUBLISHED'), status('Скрыт', 'HIDDEN')]),
            ] satisfies MenuItem[])
          : []),
      ],
    })
  }
  if (staff) {
    groups.push({
      title: 'Содержание',
      items: [
        course('Разделы', '/sections'),
        'divider',
        course('Лекции', '/lectures'),
        course('Тесты', '/tests'),
        course('Практика', '/labs'),
        'divider',
        { title: 'Вопросы теста' },
        'divider',
        submenu('Создать', [
          course('Лекцию…', '/lecture/create'),
          course('Тест…', '/test/create'),
          { title: 'Вопрос…' },
          course('Работу…', '/lab/create'),
        ]),
      ],
    })
    groups.push({
      title: 'Оценивание',
      items: [
        { title: 'Сданные работы', href: labId === undefined ? undefined : labReviewPath(labId) },
        { title: 'Статистика теста' },
        { title: 'Выгрузить результаты' },
        'divider',
        course('Ведомость', '/gradebook'),
      ],
    })
  }
  if (admin || role === 'ROLE_DEANERY') {
    groups.push({
      title: 'Отчёты',
      items: [
        { title: 'Успеваемость студентов…', href: '/reports#students' },
        { title: 'Активность преподавателей…', href: '/reports#teachers' },
      ],
    })
  }
  if (admin) {
    groups.push({
      title: 'Администрирование',
      items: [
        { title: 'Панель администратора', href: '/admin' },
        'divider',
        { title: 'Студенты', href: '/admin/students' },
        { title: 'Группы', href: '/admin/groups' },
        { title: 'Предметы', href: '/admin/subject/manage' },
        { title: 'Преподаватели', href: '/admin/teacher/manage' },
        { title: 'Деканат', href: '/admin/deanery/manage' },
      ],
    })
  }
  return groups
}
