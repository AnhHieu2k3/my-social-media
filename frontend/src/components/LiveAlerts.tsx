import { useEffect } from 'react'
import { useNavigate } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'
import { useMe } from '../lib/auth'
import { useUnreadMessages } from '../lib/chat'
import { NOTIFICATION_ICON, NOTIFICATION_TEXT, desktopAlert, notificationLink } from '../lib/notifications'
import { useRealtimeEvent } from '../lib/realtime'
import { useChatDock } from './ChatDock'
import { useToast } from './Toasts'

/**
 * Turns live events into pop-up toasts (and desktop alerts when the tab is in the background),
 * and shows the unread total in the browser tab title.
 */
export function LiveAlerts() {
  const me = useMe()
  const toast = useToast()
  const navigate = useNavigate()
  const { openChat, isChatVisible } = useChatDock()

  useRealtimeEvent('notification', (n) => {
    const title = `${n.actor.displayName} ${NOTIFICATION_TEXT[n.type]}`
    const go = () => navigate(notificationLink(n))
    toast({ user: n.actor, title, body: n.preview, icon: NOTIFICATION_ICON[n.type], onClick: go })
    desktopAlert(title, n.preview ?? '', go)
  })

  useRealtimeEvent('message', (m) => {
    // No pop-up for our own messages or when that chat is already on screen
    if (m.senderId === me.id || !m.sender) return
    const sender = m.sender
    if (isChatVisible(sender.id) && !document.hidden) return
    toast({ user: sender, title: sender.displayName, body: m.text, icon: '✉️', onClick: () => openChat(sender) })
    desktopAlert(`New message from ${sender.displayName}`, m.text, () => openChat(sender))
  })

  // "(3) social" in the tab title
  const unreadNotifications = useQuery({
    queryKey: ['unread-notifications'],
    queryFn: () => api<{ count: number }>('/notifications/unread-count'),
  }).data?.count ?? 0
  const unreadMessages = useUnreadMessages()
  useEffect(() => {
    const total = unreadNotifications + unreadMessages
    document.title = total ? `(${total}) social` : 'social'
  }, [unreadNotifications, unreadMessages])

  return null
}
