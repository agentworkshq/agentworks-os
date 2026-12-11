import { useState } from 'react'

/**
 * For the close handler of a dialog or panel: puts the focus back on the control that opened it. When that
 * control is gone by then (an empty-state button that a list replaced, say), the page's main area takes
 * the focus instead, so that it does not fall back to the top of the document.
 */
export function useFocusReturn(custom?: (event: Event) => void) {
  // Read while the dialog first renders, when the opener still has the focus.
  const [opener] = useState(() => (document.activeElement instanceof HTMLElement ? document.activeElement : null))

  return (event: Event) => {
    custom?.(event)
    if (event.defaultPrevented) return
    event.preventDefault()
    if (opener && opener !== document.body && opener.isConnected) {
      opener.focus()
      return
    }
    const main = document.querySelector('main')
    if (main) {
      main.tabIndex = -1
      main.focus({ preventScroll: true })
    }
  }
}
