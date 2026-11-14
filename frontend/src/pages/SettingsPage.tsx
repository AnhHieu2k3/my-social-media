import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Avatar } from '../components/Avatar'
import { PageHeader } from '../components/Layout'
import { api } from '../lib/api'
import { useAuth, useMe } from '../lib/auth'
import type { User } from '../lib/types'

export function SettingsPage() {
  const me = useMe()
  const { setUser } = useAuth()
  const queryClient = useQueryClient()
  const [form, setForm] = useState({ displayName: me.displayName, bio: me.bio ?? '', avatarUrl: me.avatarUrl ?? '' })
  const save = useMutation({
    mutationFn: () => api<User>('/users/me', { method: 'PATCH', body: form }),
    onSuccess: (user) => {
      setUser(user)
      queryClient.invalidateQueries({ queryKey: ['user'] })
    },
  })
  const input = 'w-full rounded-lg border border-slate-300 px-3 py-2 outline-none focus:border-sky-500'

  return (
    <>
      <PageHeader title="Edit profile" />
      <form
        onSubmit={(e) => {
          e.preventDefault()
          save.mutate()
        }}
        className="space-y-4 bg-white p-4"
      >
        <Avatar user={{ id: me.id, displayName: form.displayName || me.username, avatarUrl: form.avatarUrl || null }} size={80} />
        <label className="block">
          <span className="text-sm text-slate-600">Display name</span>
          <input className={input} maxLength={50} value={form.displayName} onChange={(e) => setForm({ ...form, displayName: e.target.value })} />
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Bio</span>
          <textarea className={input} rows={3} maxLength={300} value={form.bio} onChange={(e) => setForm({ ...form, bio: e.target.value })} />
        </label>
        <label className="block">
          <span className="text-sm text-slate-600">Avatar image URL</span>
          <input className={input} maxLength={500} placeholder="https://..." value={form.avatarUrl} onChange={(e) => setForm({ ...form, avatarUrl: e.target.value })} />
        </label>
        {save.error && <p className="text-sm text-rose-600">{save.error.message}</p>}
        {save.isSuccess && <p className="text-sm text-emerald-600">Saved.</p>}
        <button disabled={save.isPending || !form.displayName.trim()} className="rounded-full bg-slate-900 px-5 py-2 font-semibold text-white disabled:opacity-50">
          Save
        </button>
      </form>
    </>
  )
}
