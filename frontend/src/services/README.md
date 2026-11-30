# Integração com API

Os serviços deste diretório centralizam a comunicação com o backend Spring Boot. A interface visual não chama a API enquanto ela não estiver disponível, preservando o protótipo e seus estados vazios atuais.

## Configuração

Copie `.env.example` para `.env` e mantenha a URL base como `/api` (o proxy do Vite repassa para o backend):

```env
VITE_API_BASE_URL=/api
```

`http.ts` envia o cookie de sessão (`credentials: 'include'`), busca e envia o token CSRF nas escritas e avisa o `AuthContext` (`hooks/useAuth.tsx`) quando a API responde 401, o que leva o usuário de volta ao login.

## Contrato inicial

- `GET | POST | PATCH /alunos`
- `GET | POST | PATCH /patrimonio`
- `GET /visao-geral`
- `GET /financeiro/resumo`
- `GET | POST /financeiro/movimentacoes`

Os caminhos ficam concentrados em `endpoints.ts`; ajuste-os caso o contrato final do backend use nomes diferentes.
