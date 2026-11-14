import { useNavigate } from 'react-router'
import { useMe } from '../lib/auth'
import type { User } from '../lib/types'
import { Avatar } from './Avatar'
import { FollowButton } from './FollowButton'

export function UserRow({ user }: { user: User }) {
  const me = useMe()
  const navigate = useNavigate()
  return (
    <div onClick={() => navigate(`/u/${user.username}`)} className="flex cursor-pointer items-center gap-3 border-b border-slate-200 bg-white px-4 py-3 hover:bg-slate-50">
      <Avatar user={user} />
      <div className="min-w-0 flex-1">
        <div className="truncate font-semibold">{user.displayName}</div>
        <div className="truncate text-sm text-slate-500">@{user.username}</div>
        {user.bio && <div className="truncate text-sm">{user.bio}</div>}
      </div>
      {user.id !== me.id && <FollowButton user={user} />}
    </div>
  )
}
