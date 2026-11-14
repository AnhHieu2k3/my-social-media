import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../lib/api'
import type { User } from '../lib/types'

export function FollowButton({ user }: { user: User }) {
  const queryClient = useQueryClient()
  const toggle = useMutation({
    mutationFn: () => api(`/users/${user.id}/follow`, { method: user.followedByMe ? 'DELETE' : 'POST' }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['user'] })
      queryClient.invalidateQueries({ queryKey: ['users'] })
      // Feed changes once the follow event has been processed
      setTimeout(() => queryClient.invalidateQueries({ queryKey: ['posts', 'feed'] }), 1500)
    },
  })
  return (
    <button
      onClick={(e) => {
        e.stopPropagation()
        toggle.mutate()
      }}
      disabled={toggle.isPending}
      className={
        user.followedByMe
          ? 'rounded-full border border-slate-300 px-4 py-1.5 text-sm font-semibold hover:border-rose-300 hover:bg-rose-50 hover:text-rose-600'
          : 'rounded-full bg-slate-900 px-4 py-1.5 text-sm font-semibold text-white hover:bg-slate-700'
      }
    >
      {user.followedByMe ? 'Following' : 'Follow'}
    </button>
  )
}
