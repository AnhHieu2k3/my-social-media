import type { Notification } from './types'

export const NOTIFICATION_TEXT: Record<Notification['type'], string> = {
  FOLLOW: 'followed you',
  LIKE: 'liked your post',
  COMMENT: 'replied to your post',
}

export const NOTIFICATION_ICON: Record<Notification['type'], string> = { FOLLOW: '👤', LIKE: '♥', COMMENT: '💬' }

/** Where clicking a notification takes you. */
export function notificationLink(n: Notification) {
  return n.postId ? `/p/${n.postId}` : `/u/${n.actor.username}`
}

/** Shows an OS-level notification when the tab is in the background (if the user allowed it). */
export function desktopAlert(title: string, body: string, onClick: () => void) {
  if (!('Notification' in window) || window.Notification.permission !== 'granted' || !document.hidden) return
  const n = new window.Notification(title, { body, tag: `${title}:${body}` })
  n.onclick = () => {
    window.focus()
    onClick()
    n.close()
  }
}
