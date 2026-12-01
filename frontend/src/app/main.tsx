import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { SetupPage } from '../pages/setup/SetupPage'
import './styles.css'

const client = new QueryClient()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={client}>
      <SetupPage />
    </QueryClientProvider>
  </StrictMode>,
)
