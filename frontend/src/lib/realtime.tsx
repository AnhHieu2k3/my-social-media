import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { Client } from '@stomp/stompjs'
import { useQueryClient } from '@tanstack/react-query'
import { getAccessToken } from './api'
import { useAuth } from './auth'
import { insertMessage } from './chat'
import type { Conversation, Message, Notification, ReadReceipt } from './types'

/** Events pushed by the server over the WebSocket. */
export interface RealtimeEvents {
  notification: Notification
  message: Message
  typing: { userId: number }
  read: ReadReceipt
}
type EventName = keyof RealtimeEvents
type Listener<K extends EventName> = (event: RealtimeEvents[K]) => void

interface Realtime {
  connected: boolean
  /** Subscribe to an event; returns the unsubscribe function. */
  on: <K extends EventName>(name: K, listener: Listener<K>) => () => void
  /** Tell someone we are typing (throttle on the caller side). */
  sendTyping: (recipientId: number) => void
  isTyping: (userId: number) => boolean
}

const RealtimeContext = createContext<Realtime | null>(null)

/** How long a "typing" signal stays visible without a new one. */
const TYPING_MS = 4000

/**
 * Keeps one STOMP WebSocket open while signed in. Incoming events update the cached queries
 * (so lists and badges refresh by themselves) and are passed on to subscribers (toasts, chat boxes).
 */
export function RealtimeProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth()
  const queryClient = useQueryClient()
  const clientRef = useRef<Client | null>(null)
  const listeners = useRef(new Map<EventName, Set<Listener<EventName>>>())
  const [connected, setConnected] = useState(false)
  const [typingUntil, setTypingUntil] = useState<Record<number, number>>({})

  const emit = useCallback(<K extends EventName>(name: K, event: RealtimeEvents[K]) => {
    listeners.current.get(name)?.forEach((listener) => (listener as Listener<K>)(event))
  }, [])

  const stopTyping = useCallback((userId: number) => {
    setTypingUntil((t) => {
      if (!(userId in t)) return t
      const next = { ...t }
      delete next[userId]
      return next
    })
  }, [])

  useEffect(() => {
    if (!user) return
    let firstConnect = true
    const scheme = location.protocol === 'https:' ? 'wss' : 'ws'
    const client = new Client({
      brokerURL: `${scheme}://${location.host}/ws`,
      reconnectDelay: 3000,
      // Use the newest access token on every (re)connect
      beforeConnect: async () => {
        client.connectHeaders = { Authorization: `Bearer ${getAccessToken() ?? ''}` }
      },
      onConnect: () => {
        setConnected(true)
        // After a reconnect, catch up on anything pushed while we were offline
        if (!firstConnect) queryClient.invalidateQueries()
        firstConnect = false

        client.subscribe('/user/queue/notifications', (frame) => {
          queryClient.invalidateQueries({ queryKey: ['notifications'] })
          queryClient.invalidateQueries({ queryKey: ['unread-notifications'] })
          emit('notification', JSON.parse(frame.body))
        })
        client.subscribe('/user/queue/messages', (frame) => {
          const message = JSON.parse(frame.body) as Message
          insertMessage(queryClient, message)
          queryClient.invalidateQueries({ queryKey: ['conversations'] })
          stopTyping(message.senderId)
          emit('message', message)
        })
        client.subscribe('/user/queue/typing', (frame) => {
          const event = JSON.parse(frame.body) as { userId: number }
          setTypingUntil((t) => ({ ...t, [event.userId]: Date.now() + TYPING_MS }))
          emit('typing', event)
        })
        client.subscribe('/user/queue/read', (frame) => {
          const receipt = JSON.parse(frame.body) as ReadReceipt
          queryClient.setQueryData<Conversation[]>(['conversations'], (list) =>
            list?.map((c) => (c.id === receipt.conversationId ? { ...c, otherLastReadMessageId: receipt.lastReadMessageId } : c)),
          )
          emit('read', receipt)
        })
      },
      onWebSocketClose: () => setConnected(false),
    })
    clientRef.current = client
    client.activate()
    return () => {
      clientRef.current = null
      setConnected(false)
      client.deactivate()
    }
  }, [user, queryClient, emit, stopTyping])

  // Drop expired typing signals
  useEffect(() => {
    const timer = setInterval(() => {
      setTypingUntil((t) => {
        const now = Date.now()
        const live = Object.entries(t).filter(([, until]) => until > now)
        return live.length === Object.keys(t).length ? t : Object.fromEntries(live)
      })
    }, 1000)
    return () => clearInterval(timer)
  }, [])

  const on = useCallback<Realtime['on']>((name, listener) => {
    if (!listeners.current.has(name)) listeners.current.set(name, new Set())
    const set = listeners.current.get(name)!
    set.add(listener as Listener<EventName>)
    return () => {
      set.delete(listener as Listener<EventName>)
    }
  }, [])

  const sendTyping = useCallback((recipientId: number) => {
    const client = clientRef.current
    if (client?.connected) client.publish({ destination: '/app/chat.typing', body: JSON.stringify({ recipientId }) })
  }, [])

  const value = useMemo<Realtime>(
    () => ({ connected, on, sendTyping, isTyping: (userId) => (typingUntil[userId] ?? 0) > Date.now() }),
    [connected, on, sendTyping, typingUntil],
  )

  return <RealtimeContext.Provider value={value}>{children}</RealtimeContext.Provider>
}

export function useRealtime() {
  const ctx = useContext(RealtimeContext)
  if (!ctx) throw new Error('useRealtime must be used inside RealtimeProvider')
  return ctx
}

/** Runs {@code listener} for each event of the given type while the component is mounted. */
export function useRealtimeEvent<K extends EventName>(name: K, listener: Listener<K>) {
  const { on } = useRealtime()
  const latest = useRef(listener)
  latest.current = listener
  useEffect(() => on(name, (event) => latest.current(event)), [on, name])
}
