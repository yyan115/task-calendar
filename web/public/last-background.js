// The background of the last visit, until the page has set its theme.
try {
  const background = window.localStorage.getItem('task-calendar.background')
  if (background) {
    document.documentElement.style.background = background
    document.querySelector('meta[name="theme-color"]').setAttribute('content', background)
  }
} catch {
  // A browser that refuses storage shows the background of the style sheet.
}
