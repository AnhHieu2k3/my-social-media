import type { Author } from '../lib/types'

const COLORS = ['bg-rose-500', 'bg-amber-500', 'bg-emerald-500', 'bg-sky-500', 'bg-violet-500', 'bg-pink-500']

export function Avatar({ user, size = 40 }: { user: Pick<Author, 'id' | 'displayName' | 'avatarUrl'>; size?: number }) {
  const style = { width: size, height: size, fontSize: size * 0.4 }
  if (user.avatarUrl) {
    return <img src={user.avatarUrl} alt="" style={style} className="shrink-0 rounded-full object-cover" />
  }
  return (
    <div style={style} className={`flex shrink-0 items-center justify-center rounded-full font-semibold text-white ${COLORS[user.id % COLORS.length]}`}>
      {user.displayName.charAt(0).toUpperCase()}
    </div>
  )
}
