import type { Session } from '../api/client'

type Role = Session['role']

/** Пункт меню. Без адреса он выключен: ему нужен открытый курс, тест или работа. */
export type MenuItem = { title: string; href?: string } | 'divider'

export interface MenuGroup {
  title: string
  items: MenuItem[]
}

/** Меню повторяет templates/fragments/layout.html: пока часть страниц на Thymeleaf, правится в двух местах. */
export function buildMenu(role: Role): MenuGroup[] {
  const admin = role === 'ROLE_ADMIN'
  const staff = admin || role === 'ROLE_TEACHER'
  const groups: MenuGroup[] = []

  if (staff || role === 'ROLE_STUDENT') {
    groups.push({
      title: 'Курсы',
      items: [
        admin ? { title: 'Все курсы', href: '/admin/subject/manage' } : { title: 'Мои курсы', href: '/subjects' },
        'divider',
        ...(staff ? [{ title: 'Панель курса' }] : []),
        { title: 'Страница курса' },
        ...(staff ? (['divider', { title: 'Доступ групп…' }, { title: 'Статус' }] as const) : []),
      ],
    })
  }
  if (staff) {
    groups.push({
      title: 'Содержание',
      items: [
        { title: 'Разделы' },
        'divider',
        { title: 'Лекции' },
        { title: 'Тесты' },
        { title: 'Практика' },
        'divider',
        { title: 'Вопросы теста' },
        'divider',
        { title: 'Создать' },
      ],
    })
    groups.push({
      title: 'Оценивание',
      items: [
        { title: 'Сданные работы' },
        { title: 'Статистика теста' },
        { title: 'Выгрузить результаты' },
        'divider',
        { title: 'Ведомость' },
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
