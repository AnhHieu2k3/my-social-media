import { useEffect } from 'react'
import { useNavigate } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import { Avatar } from '../components/Avatar'
import { PageHeader } from '../components/Layout'
import { PagedList } from '../components/PagedList'
import { api } from '../lib/api'
import { timeAgo } from '../lib/format'
import { NOTIFICATION_ICON as ICON, NOTIFICATION_TEXT as TEXT, notificationLink } from '../lib/notifications'
import type { Notification } from '../lib/types'

export function NotificationsPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  // Opening the page marks everything as read
  useEffect(() => {
    api('/notifications/read', { method: 'POST' }).then(() => queryClient.invalidateQueries({ queryKey: ['unread-notifications'] }))
  }, [queryClient])

  return (
    <>
      <PageHeader title="Notifications" />
      <PagedList<Notification>
        queryKey={['notifications']}
        path="/notifications"
        empty="Nothing yet. When people follow you, like or reply to your posts, you'll see it here."
        render={(n) => (
          <div
            onClick={() => navigate(notificationLink(n))}
            className={`flex cursor-pointer gap-3 border-b border-slate-200 px-4 py-3 hover:bg-slate-100 ${n.read ? 'bg-white' : 'bg-sky-50'}`}
          >
            <span className="w-6 text-center text-lg">{ICON[n.type]}</span>
            <div className="min-w-0 flex-1">
              <Avatar user={n.actor} size={32} />
              <p className="mt-1">
                <b>{n.actor.displayName}</b> {TEXT[n.type]} <span className="text-sm text-slate-500">· {timeAgo(n.createdAt)}</span>
              </p>
              {n.preview && <p className="truncate text-slate-500">{n.preview}</p>}
            </div>
          </div>
        )}
      />
    </>
  )
}
