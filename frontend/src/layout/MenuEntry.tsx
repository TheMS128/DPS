import { NavDropdown } from 'react-bootstrap'
import type { Session } from '../api/client'
import { AppLink } from './AppLink'
import type { MenuItem } from './menu'

type Csrf = Session['csrf']

export function MenuEntry({ item, csrf }: { item: MenuItem; csrf: Csrf }) {
  if (item === 'divider') {
    return <NavDropdown.Divider />
  }
  if (item.items) {
    return (
      <div className="dropdown-submenu">
        {/* Нажатие не доходит до меню, иначе оно закрылось бы вместе с вложенным. */}
        <button
          type="button"
          className="dropdown-item d-flex justify-content-between"
          aria-haspopup="true"
          onClick={(event) => {
            event.stopPropagation()
            event.currentTarget.focus()
          }}
        >
          {item.title} <span aria-hidden="true">▸</span>
        </button>
        <div className="dropdown-menu">
          {item.items.map((child, index) => (
            <MenuEntry key={index} item={child} csrf={csrf} />
          ))}
        </div>
      </div>
    )
  }
  if (item.form) {
    return <PostItem title={item.title} csrf={csrf} {...item.form} />
  }
  return item.href ? (
    <NavDropdown.Item as={AppLink} href={item.href}>
      {item.title}
    </NavDropdown.Item>
  ) : (
    <NavDropdown.Item disabled>{item.title}</NavDropdown.Item>
  )
}

/** Пункт, который отправляет обычную форму: ответом станет страница Thymeleaf. */
export function PostItem(props: {
  title: string
  csrf: Csrf
  action: string
  fields?: Record<string, string>
  className?: string
}) {
  return (
    <form action={props.action} method="post">
      {Object.entries({ ...props.fields, [props.csrf.parameterName]: props.csrf.token }).map(([name, value]) => (
        <input key={name} type="hidden" name={name} value={value} />
      ))}
      <NavDropdown.Item as="button" type="submit" className={props.className}>
        {props.title}
      </NavDropdown.Item>
    </form>
  )
}
