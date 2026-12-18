// @vitest-environment jsdom
import { act, useEffect } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ToastProvider, useToast } from '../Toast'
import { click, mount } from './dom'

type Push = ReturnType<typeof useToast>['push']
const handle: { push: Push } = { push: () => {} }
const push: Push = (message, tone) => handle.push(message, tone)

function Capture() {
  const { push: fromContext } = useToast()
  useEffect(() => {
    handle.push = fromContext
  }, [fromContext])
  return null
}

beforeEach(() => {
  vi.useFakeTimers()
  mount(
    <ToastProvider>
      <Capture />
    </ToastProvider>,
  )
})

afterEach(() => {
  vi.useRealTimers()
  document.body.innerHTML = ''
})

const messages = () => Array.from(document.querySelectorAll('.tv-toast')).map((t) => t.textContent)
const region = (politeness: string) => document.querySelector(`[aria-live="${politeness}"]`)

describe('Toast', () => {
  it('keeps errors until closed and lets the others leave after 5 s', () => {
    act(() => {
      push('Import échoué', 'error')
      push('Objet enregistré', 'success')
    })
    expect(region('assertive')?.textContent).toContain('Import échoué')
    expect(region('polite')?.textContent).toContain('Objet enregistré')

    act(() => vi.advanceTimersByTime(60_000))
    expect(messages()).toHaveLength(1)
    expect(messages()[0]).toContain('Import échoué')

    click(document.querySelector('[aria-label="Fermer la notification"]'))
    expect(messages()).toHaveLength(0)
  })

  it('pauses the countdown while hovered', () => {
    act(() => push('Sauvegarde faite', 'success'))
    const toast = document.querySelector('.tv-toast')
    act(() => vi.advanceTimersByTime(3000))
    act(() => {
      toast?.dispatchEvent(new MouseEvent('mouseover', { bubbles: true, relatedTarget: document.body }))
    })
    act(() => vi.advanceTimersByTime(10_000))
    expect(messages()).toHaveLength(1)
    act(() => {
      toast?.dispatchEvent(new MouseEvent('mouseout', { bubbles: true, relatedTarget: document.body }))
    })
    act(() => vi.advanceTimersByTime(2100))
    expect(messages()).toHaveLength(0)
  })

  it('never stacks the same message twice', () => {
    act(() => {
      push('Réseau indisponible', 'error')
      push('Réseau indisponible', 'error')
    })
    expect(messages()).toHaveLength(1)
  })
})
