import { useInfiniteQuery, type QueryKey } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { api } from '../lib/api'
import type { Page } from '../lib/types'

/** Loads a cursor-paged API endpoint with a "Load more" button. */
export function PagedList<T extends { id: number }>({
  queryKey,
  path,
  render,
  empty,
}: {
  queryKey: QueryKey
  path: string
  render: (item: T) => ReactNode
  empty: ReactNode
}) {
  const query = useInfiniteQuery({
    queryKey,
    queryFn: ({ pageParam }) => api<Page<T>>(pageParam ? `${path}${path.includes('?') ? '&' : '?'}cursor=${encodeURIComponent(pageParam)}` : path),
    initialPageParam: '' as string,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
  })

  if (query.isPending) return <p className="p-6 text-center text-slate-500">Loading…</p>
  if (query.isError) return <p className="p-6 text-center text-rose-600">{query.error.message}</p>

  const items = query.data.pages.flatMap((p) => p.items)
  if (items.length === 0) return <div className="p-8 text-center text-slate-500">{empty}</div>

  return (
    <div>
      {items.map((item) => (
        <div key={item.id}>{render(item)}</div>
      ))}
      {query.hasNextPage && (
        <button
          onClick={() => query.fetchNextPage()}
          disabled={query.isFetchingNextPage}
          className="w-full py-4 text-sky-600 hover:bg-slate-100"
        >
          {query.isFetchingNextPage ? 'Loading…' : 'Load more'}
        </button>
      )}
    </div>
  )
}
