import { defineConfig, devices } from '@playwright/test'

/** Pictures of the web page for the README. */
export default defineConfig({
  testDir: 'capture',
  workers: 1,
  use: { baseURL: 'http://localhost:8080', timezoneId: process.env['TZ'] ?? 'Etc/UTC' },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'], viewport: { width: 1360, height: 850 } } }],
})
