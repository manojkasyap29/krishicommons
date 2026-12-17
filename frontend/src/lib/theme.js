const KEY = 'krishi.theme'

export function readTheme() {
  try {
    const stored = localStorage.getItem(KEY)
    if (stored === 'light' || stored === 'dark') return stored
  } catch {
    /* private browsing — fall through to the default */
  }
  return 'dark'
}

export function applyTheme(theme) {
  document.documentElement.setAttribute('data-theme', theme)
  const meta = document.querySelector('meta[name="theme-color"]')
  if (meta) meta.setAttribute('content', theme === 'light' ? '#f7f6f1' : '#0b100e')
  try {
    localStorage.setItem(KEY, theme)
  } catch {
    /* the preference simply will not persist */
  }
}
