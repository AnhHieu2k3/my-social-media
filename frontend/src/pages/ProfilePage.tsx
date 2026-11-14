import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Avatar } from '../components/Avatar'
import { useChatDock } from '../components/ChatDock'
import { FollowButton } from '../components/FollowButton'
import { PageHeader } from '../components/Layout'
import { PagedList } from '../components/PagedList'
import { PostCard } from '../components/PostCard'
import { UserRow } from '../components/UserRow'
import { api } from '../lib/api'
import { useMe } from '../lib/auth'
import type { Post, User } from '../lib/types'

type Tab = 'posts' | 'followers' | 'following'

export function ProfilePage() {
  const { username = '' } = useParams()
  const me = useMe()
  const { openChat } = useChatDock()
  const [tab, setTab] = useState<Tab>('posts')
  const query = useQuery({ queryKey: ['user', username.toLowerCase()], queryFn: () => api<User>(`/users/${encodeURIComponent(username)}`) })

  if (query.isPending) return <p className="p-6 text-center text-slate-500">Loading…</p>
  if (query.isError) return <p className="p-6 text-center text-slate-500">{query.error.message}</p>
  const user = query.data
  const isMe = user.id === me.id

  const tabClass = (t: Tab) => `flex-1 py-3 text-center text-sm font-semibold hover:bg-slate-100 ${tab === t ? 'border-b-4 border-sky-500' : 'text-slate-500'}`

  return (
    <>
      <PageHeader title={user.displayName} />
      <section className="border-b border-slate-200 bg-white px-4 py-4">
        <div className="flex items-start justify-between">
          <Avatar user={user} size={80} />
          {isMe ? (
            <Link to="/settings" className="rounded-full border border-slate-300 px-4 py-1.5 text-sm font-semibold hover:bg-slate-100">Edit profile</Link>
          ) : (
            <div className="flex gap-2">
              <button onClick={() => openChat(user)} className="rounded-full border border-slate-300 px-4 py-1.5 text-sm font-semibold hover:bg-slate-100">
                Message
              </button>
              <FollowButton user={user} />
            </div>
          )}
        </div>
        <h2 className="mt-3 text-xl font-bold">{user.displayName}</h2>
        <div className="text-slate-500">@{user.username}</div>
        {user.bio && <p className="mt-2 whitespace-pre-wrap">{user.bio}</p>}
        <div className="mt-2 text-sm text-slate-500">Joined {new Date(user.createdAt).toLocaleDateString(undefined, { month: 'long', year: 'numeric' })}</div>
        <div className="mt-2 flex gap-4 text-sm">
          <button onClick={() => setTab('following')} className="hover:underline"><b>{user.following}</b> <span className="text-slate-500">Following</span></button>
          <button onClick={() => setTab('followers')} className="hover:underline"><b>{user.followers}</b> <span className="text-slate-500">Followers</span></button>
        </div>
      </section>
      <div className="flex border-b border-slate-200 bg-white">
        <button className={tabClass('posts')} onClick={() => setTab('posts')}>Posts</button>
        <button className={tabClass('followers')} onClick={() => setTab('followers')}>Followers</button>
        <button className={tabClass('following')} onClick={() => setTab('following')}>Following</button>
      </div>
      {tab === 'posts' && (
        <PagedList<Post> queryKey={['posts', 'user', user.id]} path={`/posts/user/${user.id}`} render={(p) => <PostCard post={p} />} empty="No posts yet." />
      )}
      {tab !== 'posts' && (
        <PagedList<User> queryKey={['users', tab, user.id]} path={`/users/${user.id}/${tab}`} render={(u) => <UserRow user={u} />} empty={tab === 'followers' ? 'No followers yet.' : 'Not following anyone yet.'} />
      )}
    </>
  )
}
