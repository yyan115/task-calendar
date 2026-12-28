import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './App'
import { startSettings } from './settings'
import { text } from './strings'
import { isSupportedBrowser } from './support'
import './styles.css'

startSettings()

const root = document.getElementById('root')
if (!root) throw new Error('The page has no root element')

createRoot(root).render(
  <StrictMode>
    {isSupportedBrowser() ? <App /> : <p role="alert">{text.unsupportedBrowser}</p>}
  </StrictMode>,
)
