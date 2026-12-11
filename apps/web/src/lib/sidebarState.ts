import { useCallback, useState, useSyncExternalStore } from 'react'

const STORAGE_KEY = 'agentworks.sidebar.collapsed'
const LARGE_SCREEN = '(min-width: 64rem)'

/** Storage can be blocked or full, and the app has to work without it. */
function readCollapsed() {
  try {
    return window.localStorage.getItem(STORAGE_KEY) === 'true'
  } catch {
    return false
  }
}

function writeCollapsed(collapsed: boolean) {
  try {
    window.localStorage.setItem(STORAGE_KEY, String(collapsed))
  } catch {
    // The choice then only lasts until the page is reloaded.
  }
}

/** Whether the sidebar is collapsed. The saved choice is read before the first render. */
export function useSidebarCollapsed() {
  const [collapsed, setCollapsed] = useState(readCollapsed)
  const toggle = useCallback(() => {
    const next = !collapsed
    setCollapsed(next)
    writeCollapsed(next)
  }, [collapsed])
  return [collapsed, toggle] as const
}

function subscribe(onChange: () => void) {
  const query = window.matchMedia(LARGE_SCREEN)
  query.addEventListener('change', onChange)
  return () => query.removeEventListener('change', onChange)
}

/** True from the lg breakpoint up, where the sidebar can be collapsed. */
export function useIsLargeScreen() {
  return useSyncExternalStore(subscribe, () => window.matchMedia(LARGE_SCREEN).matches)
}
