import { useEffect } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Avatar } from '../components/Avatar'
import { ChatThread } from '../components/ChatThread'
import { PageHeader } from '../components/Layout'
import { api } from '../lib/api'
import { useConversations } from '../lib/chat'
import { timeAgo } from '../lib/format'
import { useRealtime } from '../lib/realtime'
import type { Author, User } from '../lib/types'

/** /messages, /messages/:conversationId, or /messages/new/:userId (first message to someone). */
export function MessagesPage() {
  const params = useParams()
  const conversationId = params.conversationId ? Number(params.conversationId) : null
  const newWith = params.userId ? Number(params.userId) : null
  const navigate = useNavigate()
  const { isTyping } = useRealtime()
  const conversations = useConversations()

  // Chatting with someone we already talk to: switch to the existing conversation's URL
  useEffect(() => {
    const existing = newWith && conversations.data?.find((c) => c.other.id === newWith)
    if (existing) navigate(`/messages/${existing.id}`, { replace: true })
  }, [newWith, conversations.data, navigate])

  const selected = conversations.data?.find((c) => c.id === conversationId)
  const showList = !conversationId && !newWith

  return (
    <div className="flex h-screen">
      <div className={`w-full flex-col border-r border-slate-200 md:flex md:w-80 ${showList ? 'flex' : 'hidden'}`}>
        <PageHeader title="Messages" />
        <div className="flex-1 overflow-y-auto">
          {conversations.data?.length === 0 && <p className="p-6 text-center text-sm text-slate-500">No conversations yet. Use “Message” on someone's profile.</p>}
          {conversations.data?.map((c) => (
            <Link key={c.id} to={`/messages/${c.id}`} className={`flex gap-3 border-b border-slate-100 px-4 py-3 hover:bg-slate-100 ${c.id === conversationId ? 'bg-slate-100' : 'bg-white'}`}>
              <Avatar user={c.other} />
              <div className="min-w-0 flex-1">
                <div className="flex items-baseline gap-1">
                  <span className={`truncate ${c.unread ? 'font-bold' : 'font-semibold'}`}>{c.other.displayName}</span>
                  {c.lastMessage && <span className="ml-auto shrink-0 text-xs text-slate-500">{timeAgo(c.lastMessage.createdAt)}</span>}
                </div>
                <div className={`truncate text-sm ${c.unread ? 'font-semibold text-slate-900' : 'text-slate-500'}`}>
                  {isTyping(c.other.id) ? <i className="text-sky-600">typing…</i> : c.lastMessage?.text}
                </div>
              </div>
              {c.unread > 0 && <span className="self-center rounded-full bg-sky-500 px-2 text-xs text-white">{c.unread}</span>}
            </Link>
          ))}
        </div>
      </div>
      <div className={`min-w-0 flex-1 flex-col ${showList ? 'hidden md:flex' : 'flex'}`}>
        {selected && <Chat other={selected.other} />}
        {newWith && !conversations.data?.some((c) => c.other.id === newWith) && <NewChat userId={newWith} />}
        {showList && <p className="m-auto text-slate-500">Select a conversation</p>}
      </div>
    </div>
  )
}

function NewChat({ userId }: { userId: number }) {
  const user = useQuery({ queryKey: ['user', 'id', userId], queryFn: () => api<User>(`/users/id/${userId}`) })
  if (user.isError) return <p className="m-auto text-slate-500">{user.error.message}</p>
  return user.data ? <Chat other={user.data} /> : null
}

function Chat({ other }: { other: Author }) {
  const { isTyping } = useRealtime()
  return (
    <>
      <header className="flex items-center gap-3 border-b border-slate-200 bg-white px-4 py-3">
        <Link to="/messages" className="md:hidden" aria-label="Back to conversations">←</Link>
        <Avatar user={other} size={36} />
        <div className="min-w-0">
          <Link to={`/u/${other.username}`} className="block truncate font-semibold hover:underline">{other.displayName}</Link>
          <p className="text-xs text-slate-500">{isTyping(other.id) ? 'typing…' : `@${other.username}`}</p>
        </div>
      </header>
      <ChatThread other={other} active />
    </>
  )
}
