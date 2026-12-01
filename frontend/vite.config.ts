import react from '@vitejs/plugin-react'
import { readFileSync } from 'node:fs'
import { homedir } from 'node:os'
import { join } from 'node:path'
import { defineConfig } from 'vite'

export default defineConfig(({ command, isPreview }) => {
  const plugins = [react()]
  if (command !== 'serve' || isPreview) return { plugins }

  const dataDir = process.env.LOCALAPPDATA ?? join(homedir(), '.local', 'share')
  const certDir = join(dataDir, 'planzip', 'certs')
  const certFile = process.env.PLANZIP_TLS_CERT ?? join(certDir, 'localhost.pem')
  const keyFile = process.env.PLANZIP_TLS_KEY ?? join(certDir, 'localhost-key.pem')

  return {
    plugins,
    server: {
      host: '127.0.0.1',
      port: 5173,
      strictPort: true,
      https: { cert: readFileSync(certFile), key: readFileSync(keyFile) },
      proxy: { '/api': 'http://127.0.0.1:8080' },
    },
  }
})
