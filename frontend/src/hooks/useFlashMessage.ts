import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'

// Le a mensagem de sucesso enviada via navegacao (state.success) e a remove do historico
// para que nao reapareca ao recarregar a pagina.
export function useFlashMessage(): string | null {
  const location = useLocation()
  const navigate = useNavigate()
  const [message] = useState<string | null>(() => (location.state as { success?: string } | null)?.success ?? null)
  useEffect(() => {
    if (message) navigate(location.pathname, { replace: true, state: null })
  }, [message, navigate, location.pathname])
  return message
}
