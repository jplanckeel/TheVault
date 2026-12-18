// @vitest-environment jsdom
import { act } from 'react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import Dialog from '../Dialog'
import { click, mount, press } from './dom'

afterEach(() => {
  document.body.innerHTML = ''
  document.body.style.overflow = ''
})

function opener(): HTMLButtonElement {
  const button = document.createElement('button')
  button.textContent = 'Ouvrir'
  document.body.appendChild(button)
  button.focus()
  return button
}

function Sample({ onClose, dismissible = true }: { onClose: () => void; dismissible?: boolean }) {
  return (
    <Dialog onClose={onClose} labelledBy="t" dismissible={dismissible}>
      <h2 id="t">Titre</h2>
      <button>Premier</button>
      <input type="file" hidden />
      <button data-autofocus>Principal</button>
      <button>Dernier</button>
    </Dialog>
  )
}

const byText = (text: string) => Array.from(document.querySelectorAll('button')).find((b) => b.textContent === text) ?? null

describe('Dialog', () => {
  it('is a named modal dialog that locks page scroll', () => {
    mount(<Sample onClose={() => {}} />)
    const dialog = document.querySelector('[role="dialog"]')
    expect(dialog?.getAttribute('aria-modal')).toBe('true')
    expect(dialog?.getAttribute('aria-labelledby')).toBe('t')
    expect(document.body.style.overflow).toBe('hidden')
  })

  it('focuses [data-autofocus] on open and gives focus back to the opener on close', () => {
    const button = opener()
    const root = mount(<Sample onClose={() => {}} />)
    expect(document.activeElement).toBe(byText('Principal'))
    act(() => root.unmount())
    expect(document.activeElement).toBe(button)
    expect(document.body.style.overflow).toBe('')
  })

  it('focuses the panel when nothing asks for focus', () => {
    mount(
      <Dialog onClose={() => {}} label="Info">
        <p>Texte</p>
      </Dialog>,
    )
    expect(document.activeElement?.getAttribute('role')).toBe('dialog')
  })

  it('closes on Escape unless a task is running', () => {
    const onClose = vi.fn()
    const root = mount(<Sample onClose={onClose} dismissible={false} />)
    press('Escape')
    expect(onClose).not.toHaveBeenCalled()
    act(() => root.render(<Sample onClose={onClose} />))
    press('Escape')
    expect(onClose).toHaveBeenCalledTimes(1)
  })

  it('keeps Tab inside the dialog, skipping hidden inputs', () => {
    mount(<Sample onClose={() => {}} />)
    byText('Dernier')?.focus()
    press('Tab')
    expect(document.activeElement).toBe(byText('Premier'))
    press('Tab', { shiftKey: true })
    expect(document.activeElement).toBe(byText('Dernier'))
  })

  it('closes on a backdrop click, not on a click inside', () => {
    const onClose = vi.fn()
    mount(<Sample onClose={onClose} />)
    click(byText('Premier'))
    expect(onClose).not.toHaveBeenCalled()
    click(document.querySelector('[role="dialog"]')?.parentElement ?? null)
    expect(onClose).toHaveBeenCalledTimes(1)
  })
})
