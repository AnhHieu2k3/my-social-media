import { useEffect, useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { PageHeader } from '../components/Layout'
import { UserRow } from '../components/UserRow'
import { api } from '../lib/api'
import type { User } from '../lib/types'

export function SearchPage() {
  const [text, setText] = useState('')
  const [q, setQ] = useState('')

  // Search 300 ms after typing stops
  useEffect(() => {
    const t = setTimeout(() => setQ(text.trim()), 300)
    return () => clearTimeout(t)
  }, [text])

  const results = useQuery({
    queryKey: ['users', 'search', q],
    queryFn: () => api<User[]>(`/users/search?q=${encodeURIComponent(q)}`),
    enabled: q.length > 0,
  })

  return (
    <>
      <PageHeader title="Search" />
      <div className="border-b border-slate-200 bg-white p-4">
        <input
          autoFocus
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Search people"
          className="w-full rounded-full bg-slate-100 px-4 py-2 outline-none focus:bg-white focus:ring-2 focus:ring-sky-500"
        />
      </div>
      {results.data?.map((u) => <UserRow key={u.id} user={u} />)}
      {q && results.data?.length === 0 && <p className="p-6 text-center text-slate-500">No people found for “{q}”.</p>}
    </>
  )
}
