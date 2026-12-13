import { useState } from 'react'
import type { ReactNode } from 'react'
import { NavLink, useLocation } from 'react-router-dom'
import { useAuth } from '../auth'
import { Logo, titleCase } from './ui'

interface NavItem {
  to: string
  label: string
  icon: string
  roles: string[]
}

// One list drives the whole menu. A screen a role has no business seeing never appears,
// and the backend refuses it too, so the menu is a convenience rather than the guard.
const ITEMS: NavItem[] = [
  { to: '/', label: 'Home', icon: '◉', roles: ['SUPER_ADMIN', 'SCHOOL_ADMIN', 'TEACHER', 'PARENT'] },
  { to: '/schools', label: 'Schools', icon: '▣', roles: ['SUPER_ADMIN'] },
  { to: '/students', label: 'Students', icon: '☰', roles: ['SCHOOL_ADMIN', 'TEACHER', 'PARENT'] },
  { to: '/classes', label: 'Classes', icon: '▥', roles: ['SCHOOL_ADMIN', 'TEACHER'] },
  { to: '/attendance', label: 'Attendance', icon: '✓', roles: ['SCHOOL_ADMIN', 'TEACHER', 'PARENT'] },
  { to: '/fees', label: 'Fees', icon: '₹', roles: ['SCHOOL_ADMIN', 'PARENT'] },
  { to: '/notices', label: 'Notices', icon: '◈', roles: ['SUPER_ADMIN', 'SCHOOL_ADMIN', 'TEACHER', 'PARENT'] },
  { to: '/people', label: 'Staff & parents', icon: '⚇', roles: ['SCHOOL_ADMIN'] },
]

export default function Shell({ children }: { children: ReactNode }) {
  const { user, signOut } = useAuth()
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()

  if (!user) return null
  const items = ITEMS.filter((item) => item.roles.includes(user.role))
  const current = items.find((item) => item.to === location.pathname)

  return (
    <div className="shell">
      {menuOpen && <div className="scrim" onClick={() => setMenuOpen(false)} />}

      <aside className={menuOpen ? 'sidebar is-open' : 'sidebar'}>
        <div className="sidebar-head">
          <Logo />
          <div>
            <b>EduTenant</b>
            <small>{user.schoolName ?? 'Platform'}</small>
          </div>
        </div>

        <nav className="nav">
          {items.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/'}
              onClick={() => setMenuOpen(false)}
              className={({ isActive }) => (isActive ? 'active' : '')}
            >
              <span className="nav-icon" aria-hidden="true">
                {item.icon}
              </span>
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-foot">
          <div className="whoami">{user.fullName}</div>
          <div className="whoami-role">{titleCase(user.role)}</div>
          <button className="btn-quiet btn-sm" style={{ marginTop: 8, paddingLeft: 0 }} onClick={signOut}>
            Sign out
          </button>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <button className="btn-quiet btn-sm" onClick={() => setMenuOpen(true)} aria-label="Open menu">
            ☰
          </button>
          <Logo size={24} />
          <b style={{ fontFamily: 'var(--serif)' }}>{current?.label ?? 'EduTenant'}</b>
        </header>
        <main className="content">{children}</main>
      </div>
    </div>
  )
}
