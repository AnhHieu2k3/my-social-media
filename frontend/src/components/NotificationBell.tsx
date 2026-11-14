import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'
import { timeAgo } from '../lib/format'
import { NOTIFICATION_ICON, NOTIFICATION_TEXT, notificationLink } from '../lib/notifications'
import type { Notification, Page } from '../lib/types'
import { Avatar } from './Avatar'

/** Bell in the sidebar with a dropdown of the latest notifications. Opening it marks them read. */
export function NotificationBell({ linkClass }: { linkClass: (state: { isActive: boolean }) => string }) {
  const [open, setOpen] = useState(false)
  const box = useRef<HTMLDivElement>(null)
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [permission, setPermission] = useState(() => ('Notification' in window ? window.Notification.permission : 'denied'))

  const unread = useQuery({ queryKey: ['unread-notifications'], queryFn: () => api<{ count: number }>('/notifications/unread-count') }).data?.count ?? 0
  const recent = useQuery({ queryKey: ['notifications', 'recent'], queryFn: () => api<Page<Notification>>('/notifications'), enabled: open })

  // Mark read once the list is on screen (items fetched before this keep their "new" highlight)
  useEffect(() => {
    if (open && recent.isSuccess && unread > 0) {
      api('/notifications/read', { method: 'POST' }).then(() => queryClient.setQueryData(['unread-notifications'], { count: 0 }))
    }
  }, [open, recent.isSuccess, unread, queryClient])

  // Close when clicking outside or pressing Escape
  useEffect(() => {
    if (!open) return
    const onClick = (e: MouseEvent) => box.current && !box.current.contains(e.target as Node) && setOpen(false)
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('mousedown', onClick)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('mousedown', onClick)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  return (
    <div ref={box} className="relative">
      <button onClick={() => setOpen(!open)} aria-expanded={open} aria-label={`Notifications${unread ? `, ${unread} unread` : ''}`} className={`${linkClass({ isActive: open })} w-full`}>
        <span className="relative">
          🔔
          {unread > 0 && (
            <span className="absolute -top-1.5 -right-2 min-w-4 rounded-full bg-rose-500 px-1 text-center text-[10px] leading-4 font-bold text-white sm:hidden">
              {unread > 9 ? '9+' : unread}
            </span>
          )}
        </span>
        <span className="hidden sm:inline">Notifications</span>
        {unread > 0 && <span className="ml-auto hidden rounded-full bg-rose-500 px-2 py-0.5 text-xs font-semibold text-white sm:inline">{unread > 99 ? '99+' : unread}</span>}
      </button>

      {open && (
        <div className="toast-in absolute top-0 left-full z-50 ml-2 w-80 max-w-[calc(100vw-5rem)] overflow-hidden rounded-xl border border-slate-200 bg-white shadow-xl">
          <div className="flex items-center border-b border-slate-200 px-4 py-3">
            <h2 className="font-bold">Notifications</h2>
            <Link to="/notifications" onClick={() => setOpen(false)} className="ml-auto text-sm text-sky-600 hover:underline">See all</Link>
          </div>
          {permission === 'default' && (
            <button
              onClick={() => window.Notification.requestPermission().then(setPermission)}
              className="w-full border-b border-slate-200 bg-sky-50 px-4 py-2 text-left text-sm text-sky-700 hover:bg-sky-100"
            >
              🔔 Turn on desktop alerts for when this tab is in the background
            </button>
          )}
          <div className="max-h-96 overflow-y-auto">
            {recent.isPending && <p className="p-4 text-center text-sm text-slate-500">Loading…</p>}
            {recent.data?.items.length === 0 && <p className="p-6 text-center text-sm text-slate-500">No notifications yet.</p>}
            {recent.data?.items.slice(0, 10).map((n) => (
              <button
                key={n.id}
                onClick={() => {
                  setOpen(false)
                  navigate(notificationLink(n))
                }}
                className={`flex w-full gap-3 px-4 py-2.5 text-left hover:bg-slate-100 ${n.read ? '' : 'bg-sky-50'}`}
              >
                <div className="relative">
                  <Avatar user={n.actor} size={36} />
                  <span className="absolute -right-1 -bottom-1 rounded-full bg-white px-0.5 text-xs leading-none">{NOTIFICATION_ICON[n.type]}</span>
                </div>
                <div className="min-w-0 flex-1 text-sm">
                  <p>
                    <b>{n.actor.displayName}</b> {NOTIFICATION_TEXT[n.type]}
                  </p>
                  {n.preview && <p className="truncate text-slate-500">{n.preview}</p>}
                  <p className="text-xs text-slate-400">{timeAgo(n.createdAt)}</p>
                </div>
                {!n.read && <span className="mt-2 h-2 w-2 shrink-0 rounded-full bg-sky-500" aria-label="unread" />}
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  )
}
