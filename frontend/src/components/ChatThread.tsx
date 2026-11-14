import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { useMe } from '../lib/auth'
import { markConversationRead, useConversations, useSendMessage, useThread } from '../lib/chat'
import { useRealtime } from '../lib/realtime'
import type { Author } from '../lib/types'
import { Avatar } from './Avatar'

const TYPING_SIGNAL_EVERY_MS = 2500

/**
 * The message list + input for a chat with one person. Used by the floating chat boxes and the
 * full Messages page. {@code active} = the thread is visible, so incoming messages count as read.
 */
export function ChatThread({ other, active, compact = false }: { other: Author; active: boolean; compact?: boolean }) {
  const me = useMe()
  const queryClient = useQueryClient()
  const { isTyping, sendTyping } = useRealtime()
  const conversation = useConversations().data?.find((c) => c.other.id === other.id)
  const { messages, loading, hasOlder, loadOlder, loadingOlder } = useThread(conversation?.id)
  const send = useSendMessage()
  const [text, setText] = useState('')
  const lastTypingSent = useRef(0)
  const scroller = useRef<HTMLDivElement>(null)
  const stickToBottom = useRef(true)
  const typing = isTyping(other.id)

  // Mark as read while visible and the window has focus
  useEffect(() => {
    if (!active || !conversation || conversation.unread === 0) return
    const markIfFocused = () => document.hasFocus() && markConversationRead(queryClient, conversation.id)
    markIfFocused()
    window.addEventListener('focus', markIfFocused)
    return () => window.removeEventListener('focus', markIfFocused)
  }, [active, conversation, queryClient])

  // Keep the view pinned to the newest message unless the user scrolled up to read history
  useLayoutEffect(() => {
    const el = scroller.current
    if (el && stickToBottom.current) el.scrollTop = el.scrollHeight
  }, [messages.length, typing, active])

  const onScroll = () => {
    const el = scroller.current
    if (el) stickToBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 60
  }

  const submit = () => {
    const body = text.trim()
    if (!body || send.isPending) return
    stickToBottom.current = true
    send.mutate({ recipientId: other.id, text: body }, { onSuccess: () => setText('') })
  }

  const onChange = (value: string) => {
    setText(value)
    if (value && Date.now() - lastTypingSent.current > TYPING_SIGNAL_EVERY_MS) {
      lastTypingSent.current = Date.now()
      sendTyping(other.id)
    }
  }

  const lastMine = [...messages].reverse().find((m) => m.senderId === me.id)
  const seen = !!lastMine && !!conversation && conversation.otherLastReadMessageId >= lastMine.id

  return (
    <>
      <div ref={scroller} onScroll={onScroll} className={`flex-1 overflow-y-auto bg-white ${compact ? 'space-y-1 p-3' : 'space-y-2 p-4'}`}>
        {hasOlder && (
          <button onClick={() => loadOlder()} disabled={loadingOlder} className="mx-auto block text-xs text-sky-600 hover:underline">
            {loadingOlder ? 'Loading…' : 'Load older messages'}
          </button>
        )}
        {loading && <p className="text-center text-sm text-slate-400">Loading…</p>}
        {!loading && messages.length === 0 && (
          <div className="flex h-full flex-col items-center justify-center gap-2 text-center text-sm text-slate-500">
            <Avatar user={other} size={56} />
            <p>Say hi to {other.displayName} 👋</p>
          </div>
        )}
        {messages.map((m, i) => {
          const mine = m.senderId === me.id
          const startsGroup = i === 0 || messages[i - 1].senderId !== m.senderId
          return (
            <div key={m.id}>
              <div className={`flex items-end gap-2 ${mine ? 'justify-end' : 'justify-start'} ${startsGroup && i > 0 ? 'mt-2' : ''}`}>
                {!mine && <div className="w-7">{startsGroup && <Avatar user={other} size={28} />}</div>}
                <div
                  title={new Date(m.createdAt).toLocaleString()}
                  className={`max-w-[75%] rounded-2xl px-3 py-1.5 whitespace-pre-wrap break-words ${compact ? 'text-sm' : ''} ${mine ? 'bg-sky-500 text-white' : 'bg-slate-100'}`}
                >
                  {m.text}
                </div>
              </div>
              {m.id === lastMine?.id && <p className="mt-0.5 text-right text-[11px] text-slate-400">{seen ? 'Seen' : 'Sent'}</p>}
            </div>
          )
        })}
        {typing && (
          <div className="flex items-end gap-2" aria-label={`${other.displayName} is typing`}>
            <Avatar user={other} size={28} />
            <div className="flex gap-1 rounded-2xl bg-slate-100 px-3 py-2.5">
              <span className="typing-dot h-1.5 w-1.5 rounded-full bg-slate-500" />
              <span className="typing-dot h-1.5 w-1.5 rounded-full bg-slate-500" />
              <span className="typing-dot h-1.5 w-1.5 rounded-full bg-slate-500" />
            </div>
          </div>
        )}
      </div>
      {send.error && <p className="bg-white px-3 text-xs text-rose-600">{send.error.message}</p>}
      <form
        onSubmit={(e) => {
          e.preventDefault()
          submit()
        }}
        className="flex items-end gap-2 border-t border-slate-200 bg-white p-2"
      >
        <textarea
          value={text}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={(e) => {
            // Enter sends, Shift+Enter adds a new line
            if (e.key === 'Enter' && !e.shiftKey && !e.nativeEvent.isComposing) {
              e.preventDefault()
              submit()
            }
          }}
          rows={1}
          maxLength={2000}
          placeholder="Aa"
          aria-label={`Message ${other.displayName}`}
          className="max-h-28 flex-1 resize-none rounded-2xl bg-slate-100 px-3 py-2 text-sm outline-none field-sizing-content"
        />
        <button disabled={!text.trim() || send.isPending} className="rounded-full px-3 py-2 text-sm font-semibold text-sky-600 hover:bg-sky-50 disabled:text-slate-300">
          Send
        </button>
      </form>
    </>
  )
}
