import { useEffect, useRef } from 'react'
import type { KeyboardEvent, MouseEvent, ReactNode } from 'react'
import { createPortal } from 'react-dom'

/** Where the panel sits: centred card, bottom sheet on mobile (centred from `md`), or right-hand drawer. */
export type DialogPlacement = 'center' | 'sheet' | 'drawer'

interface Props {
  onClose: () => void
  children: ReactNode
  /** Id of the visible title naming the dialog; use `label` when there is none. */
  labelledBy?: string
  label?: string
  /** False while a task runs: Escape and clicks on the backdrop are ignored. */
  dismissible?: boolean
  placement?: DialogPlacement
  /** Classes of the panel (size, surface, padding). */
  className?: string
}

const BACKDROP: Record<DialogPlacement, string> = {
  center: 'items-center justify-center p-4',
  sheet: 'items-end md:items-center justify-center p-0 md:p-6',
  drawer: 'justify-end',
}

const FOCUSABLE = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled]):not([type="hidden"])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(',')

/** Focusable elements of `root` that are actually rendered (skips `hidden` inputs). */
function focusables(root: HTMLElement): HTMLElement[] {
  return Array.from(root.querySelectorAll<HTMLElement>(FOCUSABLE)).filter((el) => el.getClientRects().length > 0)
}

/**
 * Modal dialog: moves focus inside on open (to `[data-autofocus]`, else the panel), keeps Tab
 * inside, closes on Escape and on the backdrop, locks page scroll, and gives focus back to the
 * element that opened it.
 */
export default function Dialog({ onClose, children, labelledBy, label, dismissible = true, placement = 'center', className = '' }: Props) {
  const panelRef = useRef<HTMLDivElement>(null)
  const closeRef = useRef(onClose)
  const dismissibleRef = useRef(dismissible)
  useEffect(() => {
    closeRef.current = onClose
    dismissibleRef.current = dismissible
  })

  useEffect(() => {
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const panel = panelRef.current
    const initial = panel?.querySelector<HTMLElement>('[data-autofocus]:not([disabled])') ?? panel
    initial?.focus({ preventScroll: true })

    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.body.style.overflow = overflow
      if (opener?.isConnected) opener.focus({ preventScroll: true })
    }
  }, [])

  function onKeyDown(e: KeyboardEvent<HTMLDivElement>) {
    if (e.key === 'Escape') {
      e.stopPropagation()
      if (dismissibleRef.current) closeRef.current()
      return
    }
    const panel = panelRef.current
    if (e.key !== 'Tab' || !panel) return
    const items = focusables(panel)
    if (items.length === 0) {
      e.preventDefault()
      panel.focus()
      return
    }
    const first = items[0]
    const last = items[items.length - 1]
    const active = document.activeElement
    if (e.shiftKey && (active === first || active === panel)) {
      e.preventDefault()
      last.focus()
    } else if (!e.shiftKey && active === last) {
      e.preventDefault()
      first.focus()
    }
  }

  function onBackdrop(e: MouseEvent<HTMLDivElement>) {
    if (e.target === e.currentTarget && dismissibleRef.current) closeRef.current()
  }

  return createPortal(
    <div className={`fixed inset-0 z-[100] flex bg-scrim tv-fade ${BACKDROP[placement]}`} onClick={onBackdrop} onKeyDown={onKeyDown}>
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelledBy}
        aria-label={labelledBy ? undefined : label}
        tabIndex={-1}
        className={`tv-enter focus:outline-none ${className}`}
      >
        {children}
      </div>
    </div>,
    document.body,
  )
}
