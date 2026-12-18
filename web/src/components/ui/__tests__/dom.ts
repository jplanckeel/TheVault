import { act } from 'react'
import type { ReactNode } from 'react'
import { createRoot, type Root } from 'react-dom/client'

declare global {
  var IS_REACT_ACT_ENVIRONMENT: boolean
}
globalThis.IS_REACT_ACT_ENVIRONMENT = true

// jsdom has no layout: report every element as rendered unless it sits in a `hidden` subtree.
HTMLElement.prototype.getClientRects = function (this: HTMLElement) {
  return (this.closest('[hidden]') ? [] : [new DOMRect(0, 0, 10, 10)]) as unknown as DOMRectList
}

/** Mounts `ui` in a fresh container; returns the root so tests can re-render or unmount. */
export function mount(ui: ReactNode): Root {
  const container = document.createElement('div')
  document.body.appendChild(container)
  const root = createRoot(container)
  act(() => root.render(ui))
  return root
}

/** Fires a bubbling keydown on the focused element (or `target`). */
export function press(key: string, init: KeyboardEventInit = {}, target: Element | null = document.activeElement) {
  act(() => {
    target?.dispatchEvent(new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init }))
  })
}

/** Clicks `el` with a bubbling mouse event. */
export function click(el: Element | null) {
  act(() => {
    el?.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }))
  })
}
