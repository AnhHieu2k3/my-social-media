import { Link, useNavigate } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'
import { useMe } from '../lib/auth'
import { timeAgo } from '../lib/format'
import type { Post } from '../lib/types'
import { Avatar } from './Avatar'

export function PostCard({ post }: { post: Post }) {
  const me = useMe()
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const like = useMutation({
    mutationFn: () => api(`/posts/${post.id}/like`, { method: post.likedByMe ? 'DELETE' : 'POST' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['posts'] }),
  })
  const remove = useMutation({
    mutationFn: () => api(`/posts/${post.id}`, { method: 'DELETE' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['posts'] }),
  })

  return (
    <article
      onClick={() => navigate(`/p/${post.id}`)}
      className="flex cursor-pointer gap-3 border-b border-slate-200 bg-white px-4 py-3 hover:bg-slate-50"
    >
      <Link to={`/u/${post.author.username}`} onClick={(e) => e.stopPropagation()}>
        <Avatar user={post.author} />
      </Link>
      <div className="min-w-0 flex-1">
        <div className="flex items-baseline gap-1 text-sm">
          <Link to={`/u/${post.author.username}`} onClick={(e) => e.stopPropagation()} className="truncate font-semibold hover:underline">
            {post.author.displayName}
          </Link>
          <span className="truncate text-slate-500">@{post.author.username}</span>
          <span className="text-slate-400">· {timeAgo(post.createdAt)}</span>
          {post.author.id === me.id && (
            <button
              onClick={(e) => {
                e.stopPropagation()
                if (confirm('Delete this post?')) remove.mutate()
              }}
              className="ml-auto text-xs text-slate-400 hover:text-rose-600"
            >
              Delete
            </button>
          )}
        </div>
        {post.text && <p className="mt-1 whitespace-pre-wrap break-words">{post.text}</p>}
        {post.mediaUrls.length > 0 && (
          <div className={`mt-2 grid gap-1 overflow-hidden rounded-2xl border border-slate-200 ${post.mediaUrls.length > 1 ? 'grid-cols-2' : ''}`}>
            {post.mediaUrls.map((url) => (
              <img key={url} src={url} alt="" className="max-h-96 w-full object-cover" />
            ))}
          </div>
        )}
        <div className="mt-2 flex gap-8 text-sm text-slate-500">
          <span>💬 {post.commentCount}</span>
          <button
            onClick={(e) => {
              e.stopPropagation()
              like.mutate()
            }}
            disabled={like.isPending}
            className={`hover:text-rose-600 ${post.likedByMe ? 'text-rose-600' : ''}`}
          >
            {post.likedByMe ? '♥' : '♡'} {post.likeCount}
          </button>
        </div>
      </div>
    </article>
  )
}
