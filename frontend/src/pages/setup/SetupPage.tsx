import { useQuery } from '@tanstack/react-query'
import { getSetup } from '../../shared/api/setup'

export function SetupPage() {
  const query = useQuery({
    queryKey: ['setup'],
    queryFn: ({ signal }) => getSetup(signal),
    retry: false,
    networkMode: 'always',
  })

  let label = '연결 확인 중'
  let message = '서버의 응답을 기다리고 있습니다.'
  if (!query.isFetching && query.isError) {
    label = '연결 실패'
    message = `서버 실행 상태를 확인한 뒤 다시 시도해 주세요. (${query.error.message})`
  } else if (!query.isFetching && query.isSuccess) {
    label = '연결됨'
    message = `${query.data.application} 서버가 ${query.data.status}로 응답했습니다.`
  }

  return (
    <main>
      <header><span className="wordmark">plan<span>.</span>zip</span></header>
      <h1>로컬 환경 연결</h1>
      <section aria-labelledby="connection" className="connection">
        <div className="connection-heading">
          <h2 id="connection">API 연결 상태</h2>
          <code>GET /api/setup</code>
        </div>
        <div role="status" aria-atomic="true">
          <p className="status" data-state={query.isFetching ? 'pending' : query.status}>
            {label}
          </p>
          <p className="detail">{message}</p>
        </div>
        <button type="button" disabled={query.isFetching} onClick={() => void query.refetch()}>
          다시 확인
        </button>
      </section>
    </main>
  )
}
