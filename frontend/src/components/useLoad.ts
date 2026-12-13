import { useCallback, useEffect, useState } from 'react'
import { ApiError } from '../api'

/**
 * Fetches something from the API and keeps track of whether it is still loading
 * or failed, so every screen handles those the same way.
 */
export function useLoad<T>(load: () => Promise<T>, deps: unknown[] = []) {
  const [data, setData] = useState<T | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(true)

  // The caller passes a fresh closure each render, so the dependency list drives reloads.
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const run = useCallback(load, deps)

  const reload = useCallback(() => {
    let cancelled = false
    setBusy(true)
    setError('')
    run()
      .then((result) => {
        if (!cancelled) setData(result)
      })
      .catch((cause: unknown) => {
        if (!cancelled) {
          setError(cause instanceof ApiError ? cause.message : 'Something went wrong')
        }
      })
      .finally(() => {
        if (!cancelled) setBusy(false)
      })
    return () => {
      cancelled = true
    }
  }, [run])

  useEffect(() => reload(), [reload])

  return { data, error, busy, reload, setData }
}
