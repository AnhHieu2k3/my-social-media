import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Avatar } from '../components/Avatar'
import { PageHeader } from '../components/Layout'
import { PagedList } from '../components/PagedList'
import { PostCard } from '../components/PostCard'
import { api } from '../lib/api'
import { useMe } from '../lib/auth'
import { timeAgo } from '../lib/format'
import type { Comment, Post } from '../lib/types'

export function PostPage() {
  const id = Number(useParams().id)
  const me = useMe()
  const queryClient = useQueryClient()
  const [text, setText] = useState('')
  const post = useQuery({ queryKey: ['posts', 'detail', id], queryFn: () => api<Post>(`/posts/${id}`) })

  const refresh = () => {
    queryClient.invalidateQueries({ queryKey: ['comments', id] })
    queryClient.invalidateQueries({ queryKey: ['posts'] })
  }
  const add = useMutation({
    mutationFn: () => api<Comment>(`/posts/${id}/comments`, { method: 'POST', body: { text } }),
    onSuccess: () => {
      setText('')
      refresh()
    },
  })
  const remove = useMutation({
    mutationFn: (commentId: number) => api(`/posts/${id}/comments/${commentId}`, { method: 'DELETE' }),
    onSuccess: refresh,
  })

  return (
    <>
      <PageHeader title="Post" />
      {post.isPending && <p className="p-6 text-center text-slate-500">Loading…</p>}
      {post.isError && <p className="p-6 text-center text-slate-500">{post.error.message}</p>}
      {post.data && (
        <>
          <PostCard post={post.data} />
          <form
            onSubmit={(e) => {
              e.preventDefault()
              if (text.trim()) add.mutate()
            }}
            className="flex gap-3 border-b border-slate-200 bg-white px-4 py-3"
          >
            <Avatar user={me} size={36} />
            <input value={text} onChange={(e) => setText(e.target.value)} maxLength={1000} placeholder="Write a reply" className="flex-1 outline-none" />
            <button disabled={!text.trim() || add.isPending} className="rounded-full bg-sky-500 px-4 py-1.5 text-sm font-semibold text-white disabled:opacity-50">
              Reply
            </button>
          </form>
          <PagedList<Comment>
            queryKey={['comments', id]}
            path={`/posts/${id}/comments`}
            empty="No replies yet."
            render={(c) => (
              <div className="flex gap-3 border-b border-slate-200 bg-white px-4 py-3">
                <Link to={`/u/${c.author.username}`}><Avatar user={c.author} size={36} /></Link>
                <div className="min-w-0 flex-1">
                  <div className="flex items-baseline gap-1 text-sm">
                    <Link to={`/u/${c.author.username}`} className="font-semibold hover:underline">{c.author.displayName}</Link>
                    <span className="text-slate-500">@{c.author.username} · {timeAgo(c.createdAt)}</span>
                    {(c.author.id === me.id || post.data.author.id === me.id) && (
                      <button onClick={() => remove.mutate(c.id)} className="ml-auto text-xs text-slate-400 hover:text-rose-600">Delete</button>
                    )}
                  </div>
                  <p className="whitespace-pre-wrap break-words">{c.text}</p>
                </div>
              </div>
            )}
          />
        </>
      )}
    </>
  )
}
