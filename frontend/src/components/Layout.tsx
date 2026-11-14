import { NavLink, Outlet } from 'react-router'
import { useAuth, useMe } from '../lib/auth'
import { useUnreadMessages } from '../lib/chat'
import { useRealtime } from '../lib/realtime'
import { Avatar } from './Avatar'
import { ChatDock } from './ChatDock'
import { LiveAlerts } from './LiveAlerts'
import { NotificationBell } from './NotificationBell'

function Badge({ count }: { count: number }) {
  if (!count) return null
  return <span className="ml-auto rounded-full bg-rose-500 px-2 py-0.5 text-xs font-semibold text-white">{count > 99 ? '99+' : count}</span>
}

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `flex items-center gap-3 rounded-full px-4 py-2 text-[15px] hover:bg-slate-200 ${isActive ? 'font-bold' : ''}`

export function Layout() {
  const me = useMe()
  const { logout } = useAuth()
  const { connected } = useRealtime()
  const unreadMessages = useUnreadMessages()

  return (
    <div className="mx-auto flex min-h-screen max-w-5xl">
      <nav className="sticky top-0 z-30 flex h-screen w-16 shrink-0 flex-col gap-1 border-r border-slate-200 p-2 sm:w-60 sm:p-4">
        <div className="mb-4 px-4 text-2xl font-black text-sky-600">social</div>
        <NavLink to="/" end className={linkClass}>
          <span>🏠</span><span className="hidden sm:inline">Home</span>
        </NavLink>
        <NavLink to="/search" className={linkClass}>
          <span>🔍</span><span className="hidden sm:inline">Search</span>
        </NavLink>
        <NotificationBell linkClass={linkClass} />
        <NavLink to="/messages" className={linkClass}>
          <span>✉️</span><span className="hidden sm:inline">Messages</span>
          <Badge count={unreadMessages} />
        </NavLink>
        <NavLink to={`/u/${me.username}`} className={linkClass}>
          <span>👤</span><span className="hidden sm:inline">Profile</span>
        </NavLink>
        <NavLink to="/settings" className={linkClass}>
          <span>⚙️</span><span className="hidden sm:inline">Settings</span>
        </NavLink>
        <div className="mt-auto flex items-center gap-2 px-2">
          <div className="relative">
            <Avatar user={me} size={36} />
            <span
              title={connected ? 'Live updates on' : 'Reconnecting…'}
              className={`absolute right-0 bottom-0 h-2.5 w-2.5 rounded-full ring-2 ring-slate-50 ${connected ? 'bg-emerald-500' : 'bg-slate-400'}`}
            />
          </div>
          <div className="hidden min-w-0 flex-1 sm:block">
            <div className="truncate text-sm font-semibold">{me.displayName}</div>
            <div className="truncate text-xs text-slate-500">@{me.username}</div>
          </div>
        </div>
        <button onClick={logout} className="rounded-full px-4 py-2 text-left text-sm text-slate-500 hover:bg-slate-200">
          <span className="hidden sm:inline">Log out</span>
          <span className="sm:hidden">⎋</span>
        </button>
      </nav>
      <main className="min-w-0 flex-1 border-r border-slate-200 pb-16">
        <Outlet />
      </main>
      <ChatDock />
      <LiveAlerts />
    </div>
  )
}

export function PageHeader({ title, children }: { title: string; children?: React.ReactNode }) {
  return (
    <header className="sticky top-0 z-10 flex items-center gap-3 border-b border-slate-200 bg-white/90 px-4 py-3 backdrop-blur">
      <h1 className="text-xl font-bold">{title}</h1>
      {children}
    </header>
  )
}
