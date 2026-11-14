import { useInfiniteQuery, useMutation, useQuery, useQueryClient, type InfiniteData, type QueryClient } from '@tanstack/react-query'
import { api } from './api'
import type { Conversation, Message, Page } from './types'

type Thread = InfiniteData<Page<Message>, string>

export function useConversations() {
  return useQuery({ queryKey: ['conversations'], queryFn: () => api<Conversation[]>('/messages/conversations') })
}

/** Total unread messages across all conversations. */
export function useUnreadMessages() {
  return useConversations().data?.reduce((sum, c) => sum + c.unread, 0) ?? 0
}

/** Messages of one conversation, oldest first, with "load older" paging. */
export function useThread(conversationId: number | undefined) {
  const query = useInfiniteQuery({
    queryKey: ['messages', conversationId],
    queryFn: ({ pageParam }) =>
      api<Page<Message>>(`/messages/conversations/${conversationId}${pageParam ? `?cursor=${pageParam}` : ''}`),
    initialPageParam: '' as string,
    getNextPageParam: (last) => last.nextCursor ?? undefined,
    enabled: conversationId !== undefined,
  })
  const messages = (query.data?.pages.flatMap((p) => p.items) ?? []).slice().reverse()
  return { messages, loading: query.isPending && conversationId !== undefined, hasOlder: query.hasNextPage, loadOlder: query.fetchNextPage, loadingOlder: query.isFetchingNextPage }
}

/** Puts a message into a loaded thread right away (no refetch). Ignores duplicates. */
export function insertMessage(queryClient: QueryClient, message: Message) {
  queryClient.setQueryData<Thread>(['messages', message.conversationId], (data) => {
    if (!data || data.pages.some((p) => p.items.some((m) => m.id === message.id))) return data
    const [first, ...rest] = data.pages
    return { ...data, pages: [{ ...first, items: [message, ...first.items] }, ...rest] }
  })
}

export function useSendMessage() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ recipientId, text }: { recipientId: number; text: string }) =>
      api<Message>('/messages', { method: 'POST', body: { recipientId, text } }),
    onSuccess: (message) => {
      insertMessage(queryClient, message)
      queryClient.invalidateQueries({ queryKey: ['conversations'] })
    },
  })
}

export async function markConversationRead(queryClient: QueryClient, conversationId: number) {
  // Clear the badge immediately, then tell the server
  queryClient.setQueryData<Conversation[]>(['conversations'], (list) => list?.map((c) => (c.id === conversationId ? { ...c, unread: 0 } : c)))
  await api(`/messages/conversations/${conversationId}/read`, { method: 'POST' }).catch(() => {})
}
