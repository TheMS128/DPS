import type { ComponentProps } from 'react'
import { Link } from 'react-router'
import { REACT_PAGE } from '../pages'

const reactPage = new RegExp(`^${REACT_PAGE}$`)

/** Ссылка внутри приложения: между страницами на React — без перезагрузки, на страницы Thymeleaf — обычная. */
export function AppLink({ href, ...props }: ComponentProps<'a'> & { href: string }) {
  return reactPage.test(href) ? <Link to={href} {...props} /> : <a href={href} {...props} />
}
