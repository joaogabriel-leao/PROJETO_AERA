# Guia da autenticação: passo a passo para o grupo

## 1. O que mudou

O sistema agora só pode ser usado por membros da instituição que tenham login.

- Tem tela de login. Sem login, a API responde **401** para tudo.
- Existem **3 perfis**, e cada um vê só o que precisa.
- Não existe cadastro público: **só o administrador cria contas**.
- Quem recebe uma conta nova entra com uma **senha temporária** e é obrigado a trocá-la no primeiro acesso.

### Perfis

| Perfil | Alunos | Patrimônio | Financeiro | Gerenciar usuários |
|--------|--------|------------|------------|--------------------|
| **ADMIN** | ler e editar | ler e editar | ler e editar | sim |
| **SECRETARIA** | ler e editar | ler e editar | não | não |
| **FINANCEIRO** | somente leitura | não | ler e editar | não |

---

## 2. Como funciona por baixo (resumo técnico)

1. O usuário envia e-mail e senha para `POST /api/auth/login`.
2. O backend confere a senha, que fica guardada só como hash **BCrypt**, nunca em texto.
3. Se a senha estiver certa, o backend cria uma **sessão** e o navegador recebe um cookie `JSESSIONID`:
   - `HttpOnly`: o JavaScript não consegue ler o cookie, então um script malicioso não rouba a sessão.
   - `SameSite=Lax`: outros sites não conseguem usar a sessão.
   - `Secure` em produção: o cookie só trafega por HTTPS.
4. Toda requisição de escrita (POST, PATCH, DELETE) também leva um **token CSRF**. O `frontend/src/services/http.ts` faz isso sozinho, ninguém precisa se preocupar.
5. A sessão expira após **30 minutos** sem uso.

### Proteções incluídas

- **Limite de tentativas:** 5 senhas erradas bloqueiam o e-mail por 15 minutos.
- **Mensagem genérica de erro:** o sistema não revela se o e-mail existe.
- **Mudanças valem na hora:** desativar alguém, trocar o perfil ou redefinir a senha derruba a sessão dessa pessoa imediatamente.
- **Senhas fortes:** mínimo de 12 caracteres, sem senhas óbvias e sem o nome ou o e-mail da pessoa. Recomendamos **frases**, como "meu cachorro adora surfar".
- **Rotas novas começam bloqueadas:** um endpoint sem regra de acesso responde 403.
- **Auditoria:** logins e alterações de usuários ficam no log com o prefixo `AUDIT`.

---

## 3. Preparando a máquina (só na primeira vez)

**Passo 1. Atualize o código**
```bash
git pull
```

**Passo 2. Ajuste o `frontend/.env`**
```env
VITE_API_BASE_URL=/api
```
> ⚠️ Se o `.env` estiver com `http://127.0.0.1:8080/api` ou `http://localhost:8080/api`, o login **parece funcionar, mas tudo volta 401** depois. O `/api` usa o proxy do Vite, que deixa frontend e backend na mesma origem.

**Passo 3. Se usar VS Code**, abra a paleta (`Ctrl+Shift+P`) e rode **"Java: Clean Java Language Server Workspace"**. Isso faz a extensão Java reconhecer a nova dependência do Spring Security.

---

## 4. Rodando a aplicação (dia a dia)

**Terminal 1: backend**
```bash
cd backend
APP_ADMIN_PASSWORD='uma frase longa so sua' mvn spring-boot:run
```

**Terminal 2: frontend**
```bash
cd frontend
npm install   # só se mudaram dependências
npm run dev
```

**Navegador:** abra **http://localhost:5173**

| Campo | Valor |
|-------|-------|
| E-mail | `admin@aera.local` |
| Senha | a que você colocou em `APP_ADMIN_PASSWORD` |

### Regras da senha do admin
- Entre 12 e 64 caracteres.
- **Não pode conter "admin"**, porque faz parte do e-mail.
- Se a senha não passar nas regras, o backend não sobe e explica o motivo no console.

### E se eu rodar sem `APP_ADMIN_PASSWORD`?
O backend gera uma senha aleatória e mostra no console. Procure por **"Administrador inicial criado"**. No primeiro login, ele pede para trocá-la.

> 💡 O banco H2 é zerado toda vez que o backend reinicia. Os usuários criados somem, e o admin é recriado a partir do `APP_ADMIN_PASSWORD`. Isso é esperado enquanto usarmos o H2.

---

## 5. Usando o sistema

### Cadastrar um colega (como ADMIN)
1. Vá em **Configurações → Usuários → Adicionar usuário**.
2. Preencha nome, e-mail, perfil e uma **senha temporária**.
3. Repasse a senha **pessoalmente ou por mensagem direta**, nunca em grupo.
4. No primeiro acesso, a pessoa é obrigada a criar a senha dela.

### Outras ações do ADMIN (na mesma tela)
- **Trocar perfil:** usando o seletor na linha do usuário.
- **Desativar ou reativar:** não existe exclusão, para preservar o histórico.
- **Redefinir senha:** quando alguém esquecer a senha, o admin define uma nova senha temporária.

### Qualquer usuário
- **Trocar a própria senha:** clique no seu nome no rodapé do menu lateral.
- **Sair:** botão "Sair" no menu lateral.

### Conferir se um usuário foi gravado no banco

**Pela tela:** em **Configurações → Usuários**, a lista vem direto do banco.

**Pelo console do H2** (só em dev e **só para ADMIN**):
1. Faça login como **ADMIN** em `http://localhost:5173`.
2. No **mesmo navegador**, abra `http://localhost:8080/api/h2-console`. Use `localhost`, não `127.0.0.1`.
3. Conecte com **JDBC URL** `jdbc:h2:mem:aera`, **User Name** `sa` e **Password** em branco.
4. Rode a consulta:
   ```sql
   SELECT id, name, email, role, active, must_change_password, created_at, last_login_at
   FROM app_users;
   ```
   A coluna `password_hash` deve começar com `{bcrypt}$2a$12$...`. A senha original não fica salva em lugar nenhum.

**Pelo console do backend:** ao criar um usuário, aparece uma linha `AUDIT usuario criado id=...`.

> ⚠️ **Abriu o console do H2 e apareceu "Whitelabel Error Page ... status=403"?**
> Você está logado com um usuário que **não é ADMIN**. O navegador usa o mesmo
> cookie de sessão para `localhost:5173` e `localhost:8080`. Então, se você saiu
> do admin e entrou com o usuário novo, o console do H2 recebe a sessão desse
> usuário e bloqueia o acesso. Isso é esperado.
>
> **Para testar dois usuários ao mesmo tempo**, use uma **janela anônima**
> (`Ctrl+Shift+N` no Chrome/Edge, `Ctrl+Shift+P` no Firefox):
> - na janela normal, fique como **ADMIN** e use o console do H2;
> - na janela anônima, entre com o **usuário novo**.
>
> Cada janela guarda o próprio cookie, então uma sessão não derruba a outra.

---

## 6. Para quem desenvolve

### Criei um endpoint novo no backend. E agora?
Adicione a regra de acesso em:
```
backend/src/main/java/br/com/aera/backend/auth/security/SecurityConfig.java
```
Exemplo:
```java
.requestMatchers(mvc.pattern("/financeiro/**")).hasAnyRole(ADMIN, FINANCEIRO)
```
Sem essa regra, o endpoint responde **403**. É de propósito: esquecer a regra não deixa nada aberto.

### Mudei uma permissão. Onde mais preciso alterar?
No espelho do frontend, em `frontend/src/utils/permissions.ts`. Ele serve **só para esconder menus e botões**. Quem protege os dados de verdade é o backend.

### Testes de controller
Testes que não são sobre segurança devem rodar como ADMIN logado. Basta adicionar:
```java
@SpringBootTest
@AutoConfigureMockMvc
@Import(AuthenticatedAdminMockMvc.class)
class MeuControllerTest { ... }
```
As regras de acesso já têm testes próprios em `SecurityRulesTest` e `AuthFlowTest`.

### Chamadas à API no frontend
Continue usando `request()` de `services/http.ts`. O cookie, o token CSRF e o redirecionamento para o login em caso de 401 já são tratados lá. **Não use `fetch` direto.**

---

## 7. Problemas comuns

| Sintoma | Causa provável | Solução |
|---------|----------------|---------|
| Login funciona, mas tudo volta 401 | `.env` apontando para `127.0.0.1:8080` | Usar `VITE_API_BASE_URL=/api` e acessar por `localhost:5173` |
| Backend não sobe: "A senha nao pode conter..." | Senha do admin fora das regras | Escolher outra frase em `APP_ADMIN_PASSWORD` |
| `NoClassDefFoundError: PasswordEncoder` nos testes | VS Code compilou com o classpath antigo | Rodar "Java: Clean Java Language Server Workspace" |
| "Muitas tentativas de login" | 5 senhas erradas seguidas | Esperar 15 min ou reiniciar o backend (em dev) |
| "Whitelabel Error Page" 403 no console do H2 | Navegador logado com usuário que não é ADMIN | Entrar como ADMIN ou testar o outro usuário em janela anônima (seção 5) |
| Usuário criado "sumiu" | O H2 é zerado ao reiniciar o backend | Esperado em dev: cadastrar de novo |
| Erro 403 em uma rota nova | Rota sem regra no `SecurityConfig` | Adicionar a regra (seção 6) |
| Não vejo o menu Financeiro/Patrimônio | Seu perfil não tem acesso | Pedir ao ADMIN para ajustar o perfil |

---

## 8. Colocando em produção: o primeiro administrador

O primeiro admin é definido **uma única vez**, ao publicar o sistema. Depois,
tudo é feito pela tela do sistema.

**Passo 1. A instituição escolhe quem será o primeiro administrador**
(normalmente alguém da coordenação ou da direção).

**Passo 2. Quem publica o sistema define no servidor as variáveis de ambiente:**

| Variável | Exemplo |
|----------|---------|
| `APP_ADMIN_EMAIL` | `coordenacao@aera.org.br` |
| `APP_ADMIN_PASSWORD` | uma frase provisória forte: `girassol azul na praia de domingo` |
| `APP_ADMIN_NAME` | `Maria Souza` |

**Passo 3. O sistema sobe pela primeira vez.** Com o banco vazio, ele cria o
administrador. Sem essas variáveis, o sistema **não sobe** e avisa o motivo.

**Passo 4. A senha provisória é entregue à pessoa escolhida** pessoalmente ou
por mensagem particular, nunca em grupo.

**Passo 5. O administrador entra no site** com o e-mail e a senha provisória.
O sistema **obriga a criar uma senha nova** antes de liberar qualquer tela.
Assim, quem configurou o servidor não fica sabendo a senha definitiva.

**Passo 6. Apague o `APP_ADMIN_PASSWORD` do servidor.** Ele só é usado quando o
banco não tem nenhum usuário. Depois do primeiro início, o sistema o ignora, e
não convém deixar uma senha guardada à toa.

**Passo 7. O administrador cadastra a equipe** em **Configurações → Usuários**:
1. primeiro, **um segundo administrador**, para alguém sempre conseguir
   recuperar o acesso se um admin esquecer a senha;
2. depois, a secretaria e o financeiro, cada um com o seu perfil.

**Passo 8. Cada pessoa faz o primeiro acesso** com a senha temporária recebida
e cria a própria senha.

> **E em desenvolvimento?** Com `APP_ADMIN_PASSWORD` definido, a troca **não**
> é exigida, porque o H2 é zerado a cada reinício e a troca seria pedida toda
> vez. Sem `APP_ADMIN_PASSWORD`, a senha é gerada e a troca é exigida.

---

## 9. Antes de publicar em produção (checklist)

- [ ] Servir **com HTTPS**. Sem HTTPS, ninguém consegue logar.
- [ ] Frontend e API **no mesmo domínio** (ex.: `aera.org.br` e `aera.org.br/api`).
- [ ] **Configurar um banco de dados real (ex.: PostgreSQL) em `DB_URL`.** Sem ele, a produção usa H2 em memória e **todos os dados somem a cada reinício**.
- [ ] Definir `APP_ADMIN_EMAIL` e `APP_ADMIN_PASSWORD` no servidor. Sem elas, a aplicação não sobe, de propósito (seção 8).
- [ ] Após o primeiro acesso do admin, remover `APP_ADMIN_PASSWORD` do servidor.
- [ ] Definir `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` e `APP_CORS_ALLOWED_ORIGINS`.
- [ ] Se houver proxy reverso (nginx etc.), ativar `server.forward-headers-strategy=native`.
- [ ] Rodar com `--spring.profiles.active=prod`.
