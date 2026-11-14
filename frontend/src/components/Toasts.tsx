import { createContext, useCallback, useContext, useState, type ReactNode } from 'react'
import type { Author } from '../lib/types'
import { Avatar } from './Avatar'

export interface ToastInput {
  user: Author
  title: string
  body?: string | null
  icon?: string
  onClick?: () => void
}

interface Toast extends ToastInput {
  id: number
}

const ToastContext = createContext<(toast: ToastInput) => void>(() => {})

const SHOW_MS = 5000
const MAX_TOASTS = 4
let nextId = 1

/** Small pop-up cards in the top-right corner that disappear after a few seconds. */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])

  const dismiss = useCallback((id: number) => setToasts((list) => list.filter((t) => t.id !== id)), [])

  const show = useCallback(
    (input: ToastInput) => {
      const toast = { ...input, id: nextId++ }
      setToasts((list) => [...list, toast].slice(-MAX_TOASTS))
      setTimeout(() => dismiss(toast.id), SHOW_MS)
    },
    [dismiss],
  )

  return (
    <ToastContext.Provider value={show}>
      {children}
      <div className="pointer-events-none fixed top-4 right-4 z-50 flex w-80 max-w-[calc(100vw-2rem)] flex-col gap-2" aria-live="polite">
        {toasts.map((t) => (
          <div
            key={t.id}
            role="status"
            onClick={() => {
              t.onClick?.()
              dismiss(t.id)
            }}
            className="toast-in pointer-events-auto flex cursor-pointer gap-3 rounded-xl border border-slate-200 bg-white p-3 shadow-lg hover:bg-slate-50"
          >
            <div className="relative">
              <Avatar user={t.user} size={40} />
              {t.icon && <span className="absolute -right-1 -bottom-1 rounded-full bg-white px-0.5 text-sm leading-none">{t.icon}</span>}
            </div>
            <div className="min-w-0 flex-1">
              <p className="text-sm">{t.title}</p>
              {t.body && <p className="truncate text-sm text-slate-500">{t.body}</p>}
            </div>
            <button
              aria-label="Dismiss"
              onClick={(e) => {
                e.stopPropagation()
                dismiss(t.id)
              }}
              className="self-start text-slate-400 hover:text-slate-700"
            >
              ×
            </button>
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export function useToast() {
  return useContext(ToastContext)
}
