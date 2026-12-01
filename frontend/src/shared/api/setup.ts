export async function getSetup(signal: AbortSignal) {
  const response = await fetch('/api/setup', { signal })
  if (!response.ok) {
    throw new Error(`서버가 HTTP ${response.status}로 응답했습니다.`)
  }

  const body: unknown = await response.json()
  if (
    body === null || typeof body !== 'object' ||
    !('application' in body) || body.application !== 'plan.zip' ||
    !('status' in body) || body.status !== 'ready'
  ) {
    throw new Error('예상한 서버 응답을 받지 못했습니다.')
  }

  return { application: body.application, status: body.status }
}
