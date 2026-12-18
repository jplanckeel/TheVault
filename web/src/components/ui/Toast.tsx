import { createContext, useCallback, useContext, useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import MaterialIcon from './MaterialIcon'

type ToastTone = 'success' | 'error' | 'info'

interface Toast {
  id: number
  tone: ToastTone
  message: string
}

interface Ctx {
  push: (message: string, tone?: ToastTone) => void
}

const ToastCtx = createContext<Ctx | null>(null)

const TONES: Record<ToastTone, { icon: string; kicker: string; bg: string }> = {
  success: { icon: 'check', kicker: 'Fait', bg: 'var(--toast-success)' },
  error: { icon: 'priority_high', kicker: 'Erreur', bg: 'var(--toast-error)' },
  info: { icon: 'info', kicker: 'Info', bg: 'var(--toast-info)' },
}

/** How long a success or info toast stays; errors stay until closed. */
const AUTO_DISMISS_MS = 5000

/**
 * Console-trophy style notifications (pill, bottom of the screen). Errors are announced at once
 * (`aria-live="assertive"`) and stay until closed; the others are polite and leave on their own,
 * paused while hovered or focused. The same message is never stacked twice.
 */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const push = useCallback((message: string, tone: ToastTone = 'info') => {
    setToasts((prev) =>
      prev.some((t) => t.tone === tone && t.message === message)
        ? prev
        : [...prev, { id: Date.now() + Math.random(), tone, message }],
    )
  }, [])
  const remove = useCallback((id: number) => setToasts((prev) => prev.filter((t) => t.id !== id)), [])

  const list = (errors: boolean) =>
    toasts
      .filter((t) => (t.tone === 'error') === errors)
      .map((t) => <ToastItem key={t.id} toast={t} onDone={remove} />)

  return (
    <ToastCtx.Provider value={{ push }}>
      {children}
      <div className="fixed inset-x-4 bottom-28 md:bottom-6 md:left-auto md:right-6 z-[200] flex flex-col items-center md:items-end pointer-events-none">
        <div className={`flex flex-col items-center md:items-end gap-2 ${toasts.some((t) => t.tone === 'error') ? 'mb-2' : ''}`} aria-live="assertive" aria-relevant="additions">
          {list(true)}
        </div>
        <div className="flex flex-col items-center md:items-end gap-2" aria-live="polite" aria-relevant="additions">
          {list(false)}
        </div>
      </div>
    </ToastCtx.Provider>
  )
}

function ToastItem({ toast, onDone }: { toast: Toast; onDone: (id: number) => void }) {
  const persistent = toast.tone === 'error'
  const [paused, setPaused] = useState(false)
  const remaining = useRef(AUTO_DISMISS_MS)

  useEffect(() => {
    if (persistent || paused) return
    const started = Date.now()
    const timer = setTimeout(() => onDone(toast.id), remaining.current)
    return () => {
      clearTimeout(timer)
      remaining.current -= Date.now() - started
    }
  }, [persistent, paused, onDone, toast.id])

  const tone = TONES[toast.tone]
  return (
    <div
      className="tv-toast tv-enter pointer-events-auto"
      onMouseEnter={() => setPaused(true)}
      onMouseLeave={() => setPaused(false)}
      onFocus={() => setPaused(true)}
      onBlur={() => setPaused(false)}
    >
      <span className="tv-toast-medal" style={{ background: tone.bg }} aria-hidden="true">
        <MaterialIcon name={tone.icon} size={20} />
      </span>
      <span className="flex flex-col gap-0.5 min-w-0 flex-1">
        <span className="tv-toast-kicker">{tone.kicker}</span>
        <span className="text-[14px] font-semibold leading-snug break-words">{toast.message}</span>
      </span>
      <button type="button" className="tv-toast-close" aria-label="Fermer la notification" onClick={() => onDone(toast.id)}>
        <MaterialIcon name="close" size={18} />
      </button>
    </div>
  )
}

// eslint-disable-next-line react-refresh/only-export-components -- hook colocated with its provider
export function useToast(): Ctx {
  return useContext(ToastCtx) ?? { push: () => {} }
}
