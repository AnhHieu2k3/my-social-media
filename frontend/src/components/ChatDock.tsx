import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { Link, useLocation, useNavigate } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { api } from '../lib/api'
import { useConversations, useUnreadMessages } from '../lib/chat'
import { timeAgo } from '../lib/format'
import { useRealtime } from '../lib/realtime'
import type { Author, User } from '../lib/types'
import { Avatar } from './Avatar'
import { ChatThread } from './ChatThread'

interface OpenChat {
  user: Author
  minimized: boolean
}

interface Dock {
  /** Opens (or focuses) a chat box with someone. On small screens goes to the Messages page instead. */
  openChat: (user: Author) => void
  closeChat: (userId: number) => void
  toggleMinimized: (userId: number) => void
  /** True when a chat with this user is on screen (open box, not minimized, or the Messages page). */
  isChatVisible: (userId: number) => boolean
  chats: OpenChat[]
}

const DockContext = createContext<Dock | null>(null)

const MAX_OPEN = 3
const isSmallScreen = () => window.matchMedia('(max-width: 767px)').matches

export function ChatDockProvider({ children }: { children: ReactNode }) {
  const [chats, setChats] = useState<OpenChat[]>([])
  const navigate = useNavigate()
  const location = useLocation()
  const onMessagesPage = location.pathname.startsWith('/messages')

  const openChat = useCallback(
    (user: Author) => {
      if (isSmallScreen()) {
        navigate(`/messages/new/${user.id}`)
        return
      }
      setChats((list) => {
        const rest = list.filter((c) => c.user.id !== user.id)
        // Newest box goes next to the launcher; the oldest closes when there are too many
        return [{ user, minimized: false }, ...rest].slice(0, MAX_OPEN)
      })
    },
    [navigate],
  )

  const value = useMemo<Dock>(
    () => ({
      chats,
      openChat,
      closeChat: (userId) => setChats((list) => list.filter((c) => c.user.id !== userId)),
      toggleMinimized: (userId) => setChats((list) => list.map((c) => (c.user.id === userId ? { ...c, minimized: !c.minimized } : c))),
      isChatVisible: (userId) => onMessagesPage || chats.some((c) => c.user.id === userId && !c.minimized),
    }),
    [chats, openChat, onMessagesPage],
  )

  return <DockContext.Provider value={value}>{children}</DockContext.Provider>
}

export function useChatDock() {
  const ctx = useContext(DockContext)
  if (!ctx) throw new Error('useChatDock must be used inside ChatDockProvider')
  return ctx
}

/** The bottom-right dock: open chat boxes plus the "Messages" launcher. Hidden on the Messages page. */
export function ChatDock() {
  const { chats } = useChatDock()
  const location = useLocation()
  if (location.pathname.startsWith('/messages')) return null

  return (
    <div className="fixed right-4 bottom-0 z-40 hidden items-end gap-3 md:flex">
      {chats
        .slice()
        .reverse()
        .map((c) => (
          <ChatWindow key={c.user.id} chat={c} />
        ))}
      <Launcher />
    </div>
  )
}

function ChatWindow({ chat }: { chat: OpenChat }) {
  const { closeChat, toggleMinimized } = useChatDock()
  const { isTyping } = useRealtime()
  const unread = useConversations().data?.find((c) => c.other.id === chat.user.id)?.unread ?? 0

  return (
    <section
      aria-label={`Chat with ${chat.user.displayName}`}
      className={`toast-in flex w-80 flex-col overflow-hidden rounded-t-xl border border-b-0 border-slate-200 bg-white shadow-xl ${chat.minimized ? '' : 'h-[440px]'}`}
    >
      <header
        onClick={() => toggleMinimized(chat.user.id)}
        className={`flex cursor-pointer items-center gap-2 border-b border-slate-200 px-3 py-2 ${unread && chat.minimized ? 'bg-sky-50' : 'bg-white'}`}
      >
        <Avatar user={chat.user} size={32} />
        <div className="min-w-0 flex-1">
          <Link to={`/u/${chat.user.username}`} onClick={(e) => e.stopPropagation()} className="block truncate text-sm font-semibold hover:underline">
            {chat.user.displayName}
          </Link>
          <p className="truncate text-xs text-slate-500">{isTyping(chat.user.id) ? 'typing…' : `@${chat.user.username}`}</p>
        </div>
        {unread > 0 && chat.minimized && <span className="rounded-full bg-rose-500 px-1.5 text-xs font-semibold text-white">{unread}</span>}
        <button aria-label={chat.minimized ? 'Expand' : 'Minimize'} className="rounded px-1.5 text-slate-500 hover:bg-slate-100">
          {chat.minimized ? '▴' : '▾'}
        </button>
        <button
          aria-label="Close chat"
          onClick={(e) => {
            e.stopPropagation()
            closeChat(chat.user.id)
          }}
          className="rounded px-1.5 text-slate-500 hover:bg-slate-100"
        >
          ×
        </button>
      </header>
      {!chat.minimized && <ChatThread other={chat.user} active compact />}
    </section>
  )
}

function Launcher() {
  const [open, setOpen] = useState(false)
  const [search, setSearch] = useState('')
  const [q, setQ] = useState('')
  const { openChat } = useChatDock()
  const { isTyping } = useRealtime()
  const conversations = useConversations()
  const unread = useUnreadMessages()

  useEffect(() => {
    const t = setTimeout(() => setQ(search.trim()), 300)
    return () => clearTimeout(t)
  }, [search])

  const people = useQuery({
    queryKey: ['users', 'search', q],
    queryFn: () => api<User[]>(`/users/search?q=${encodeURIComponent(q)}`),
    enabled: open && q.length > 0,
  })

  const start = (user: Author) => {
    openChat(user)
    setSearch('')
  }

  return (
    <section className="flex w-80 flex-col overflow-hidden rounded-t-xl border border-b-0 border-slate-200 bg-white shadow-xl">
      <button onClick={() => setOpen(!open)} aria-expanded={open} className="flex items-center gap-2 px-4 py-3 text-left hover:bg-slate-50">
        <span className="font-semibold">Messages</span>
        {unread > 0 && <span className="rounded-full bg-rose-500 px-2 text-xs font-semibold text-white">{unread}</span>}
        <span className="ml-auto text-slate-500">{open ? '▾' : '▴'}</span>
      </button>
      {open && (
        <div className="flex h-[400px] flex-col border-t border-slate-200">
          <div className="p-2">
            <input
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Search people to message"
              className="w-full rounded-full bg-slate-100 px-3 py-1.5 text-sm outline-none focus:ring-2 focus:ring-sky-500"
            />
          </div>
          <div className="flex-1 overflow-y-auto">
            {q ? (
              <>
                {people.data?.map((u) => (
                  <button key={u.id} onClick={() => start(u)} className="flex w-full items-center gap-3 px-3 py-2 text-left hover:bg-slate-100">
                    <Avatar user={u} size={36} />
                    <div className="min-w-0">
                      <div className="truncate text-sm font-semibold">{u.displayName}</div>
                      <div className="truncate text-xs text-slate-500">@{u.username}</div>
                    </div>
                  </button>
                ))}
                {people.data?.length === 0 && <p className="p-4 text-center text-sm text-slate-500">No people found.</p>}
              </>
            ) : (
              <>
                {conversations.data?.length === 0 && <p className="p-4 text-center text-sm text-slate-500">No conversations yet. Search for someone above.</p>}
                {conversations.data?.map((c) => (
                  <button key={c.id} onClick={() => start(c.other)} className="flex w-full items-center gap-3 px-3 py-2 text-left hover:bg-slate-100">
                    <Avatar user={c.other} size={40} />
                    <div className="min-w-0 flex-1">
                      <div className="flex items-baseline gap-1">
                        <span className={`truncate text-sm ${c.unread ? 'font-bold' : 'font-semibold'}`}>{c.other.displayName}</span>
                        {c.lastMessage && <span className="ml-auto shrink-0 text-[11px] text-slate-400">{timeAgo(c.lastMessage.createdAt)}</span>}
                      </div>
                      <div className={`truncate text-xs ${c.unread ? 'font-semibold text-slate-900' : 'text-slate-500'}`}>
                        {isTyping(c.other.id) ? <i className="text-sky-600">typing…</i> : c.lastMessage?.text}
                      </div>
                    </div>
                    {c.unread > 0 && <span className="h-2.5 w-2.5 shrink-0 rounded-full bg-sky-500" aria-label={`${c.unread} unread`} />}
                  </button>
                ))}
              </>
            )}
          </div>
          <Link to="/messages" className="border-t border-slate-200 py-2 text-center text-sm text-sky-600 hover:bg-slate-50">
            Open full inbox
          </Link>
        </div>
      )}
    </section>
  )
}
