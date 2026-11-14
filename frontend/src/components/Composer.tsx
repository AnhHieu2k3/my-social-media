import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'
import { useMe } from '../lib/auth'
import type { Post } from '../lib/types'
import { Avatar } from './Avatar'

const MAX = 2000

export function Composer() {
  const me = useMe()
  const [text, setText] = useState('')
  const [imageUrl, setImageUrl] = useState('')
  const [showImage, setShowImage] = useState(false)
  const queryClient = useQueryClient()

  const create = useMutation({
    mutationFn: () => api<Post>('/posts', { method: 'POST', body: { text, mediaUrls: imageUrl ? [imageUrl] : [] } }),
    onSuccess: () => {
      setText('')
      setImageUrl('')
      setShowImage(false)
      // The feed is filled asynchronously (Kafka fan-out); refetch shortly after posting.
      queryClient.invalidateQueries({ queryKey: ['posts'] })
      setTimeout(() => queryClient.invalidateQueries({ queryKey: ['posts'] }), 1000)
    },
  })

  const canPost = (text.trim() || imageUrl.trim()) && text.length <= MAX && !create.isPending

  return (
    <div className="flex gap-3 border-b border-slate-200 bg-white px-4 py-3">
      <Avatar user={me} />
      <form
        className="flex-1"
        onSubmit={(e) => {
          e.preventDefault()
          if (canPost) create.mutate()
        }}
      >
        <textarea
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="What's happening?"
          rows={3}
          className="w-full resize-none text-lg outline-none placeholder:text-slate-400"
        />
        {showImage && (
          <input
            value={imageUrl}
            onChange={(e) => setImageUrl(e.target.value)}
            placeholder="Image URL (https://...)"
            className="mb-2 w-full rounded-lg border border-slate-300 px-3 py-1.5 text-sm outline-none focus:border-sky-500"
          />
        )}
        {create.error && <p className="mb-2 text-sm text-rose-600">{create.error.message}</p>}
        <div className="flex items-center gap-3 border-t border-slate-100 pt-2">
          <button type="button" onClick={() => setShowImage(!showImage)} className="text-sky-600" title="Add image">
            🖼️
          </button>
          <span className={`ml-auto text-sm ${text.length > MAX ? 'text-rose-600' : 'text-slate-400'}`}>
            {text.length > MAX - 200 ? MAX - text.length : ''}
          </span>
          <button disabled={!canPost} className="rounded-full bg-sky-500 px-5 py-1.5 font-semibold text-white disabled:opacity-50">
            Post
          </button>
        </div>
      </form>
    </div>
  )
}
