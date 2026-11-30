# Projeto AERA

Aplicação full stack organizada como **monorepo**: o frontend (React + Vite)
e o backend (Spring Boot) convivem no mesmo repositório, cada um em sua pasta.

---

## Arquitetura

```
PROJETO_AERA/
├── frontend/                 # Aplicação web (React + Vite + TypeScript)
│   ├── src/
│   │   ├── components/       # Componentes de UI reutilizáveis
│   │   ├── pages/            # Telas (Alunos, Financeiro, Patrimônio, etc.)
│   │   ├── services/         # Camada de comunicação com a API do backend
│   │   ├── hooks/            # Hooks customizados
│   │   ├── types/            # Tipos TypeScript compartilhados
│   │   └── utils/            # Funções utilitárias
│   ├── .env.example          # Modelo das variáveis de ambiente (copiar p/ .env)
│   └── package.json
│
├── backend/                  # API REST (Spring Boot + Java 21 + Maven)
│   ├── src/main/java/br/com/aera/backend/
│   │   └── BackendApplication.java   # Classe principal (ponto de entrada)
│   ├── src/main/resources/
│   │   ├── application.properties       # Config comum + profile padrão (dev)
│   │   ├── application-dev.properties    # Config de desenvolvimento
│   │   └── application-prod.properties   # Config de produção (travada)
│   ├── src/test/java/...              # Testes
│   └── pom.xml                        # Dependências e build (Maven)
│
└── README.md                 # Este arquivo
```

### Como as camadas se comunicam

```
[ Navegador ]
      │
      ▼
[ Frontend  ]  React + Vite   → roda em http://localhost:5173
      │
      │  chamadas HTTP (fetch) usando VITE_API_BASE_URL
      ▼
[ Backend   ]  Spring Boot    → roda em http://localhost:8080/api
      │
      ▼
[ Banco     ]  H2 em memória (desenvolvimento) — definitivo a definir pelo grupo
```

O frontend concentra todas as chamadas de rede em `frontend/src/services/`.
A URL base da API é lida da variável `VITE_API_BASE_URL` (padrão `/api`). Em
desenvolvimento, o proxy do Vite repassa `/api` para `http://127.0.0.1:8080/api`,
onde o backend escuta.

---

## Pré-requisitos

| Ferramenta | Versão usada no projeto | Para quê |
|------------|-------------------------|----------|
| Node.js    | 18+ (recomendado 20+)   | Rodar o frontend |
| npm        | acompanha o Node        | Gerenciar pacotes do frontend |
| Java (JDK) | 21                      | Rodar o backend |
| Maven      | 3.9+                    | Build do backend |

---

## Como rodar

> Frontend e backend sobem separadamente, em terminais diferentes.

### 1. Backend (Spring Boot)

```bash
cd backend
mvn spring-boot:run
```

A API ficará disponível em `http://localhost:8080/api`.

> Ao rodar assim, a aplicação sobe no **profile `dev`** (é o padrão). Veja a
> seção **"Ambientes (profiles dev/prod)"** abaixo para entender o que isso
> significa e como rodar em produção.

Outros comandos úteis:

```bash
mvn clean test       # compila e roda os testes (usa o profile dev)
mvn clean package    # gera o .jar em backend/target/
```

---

## Ambientes (profiles dev/prod) — backend

O backend usa **Spring Profiles**: é o **mesmo código** que se comporta de
forma diferente dependendo do ambiente. Não são dois projetos — é uma só
aplicação com dois "modos" de execução.

As configurações ficam divididas em três arquivos em
`backend/src/main/resources/`:

| Arquivo | Conteúdo |
|---------|----------|
| `application.properties` | Configuração **comum** aos dois ambientes (porta, context-path, CORS) e define o profile padrão (`dev`). |
| `application-dev.properties` | Específico de **desenvolvimento**. |
| `application-prod.properties` | Específico de **produção**. |

### O que muda entre os ambientes

| Configuração | `dev` (desenvolvimento) | `prod` (produção) |
|--------------|-------------------------|-------------------|
| Banco de dados | H2 em memória (fixo) | Lido de variáveis de ambiente (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) |
| Console web do H2 (`/api/h2-console`) | **Ligado** (fácil inspecionar dados) | **Desligado** (segurança) |
| Logs de SQL (`show-sql`) | **Ligados** (ajudam a depurar) | **Desligados** (não vazar dados nos logs) |
| Detalhes de erro nas respostas | Padrão | **Ocultados** (não expor stack trace) |
| Origens de CORS | `localhost` | Definidas por `APP_CORS_ALLOWED_ORIGINS` |
| Cookie de sessão `Secure` | Desligado (localhost usa http) | **Ligado** (exige HTTPS) |
| Admin inicial sem senha definida | Senha aleatória exibida no console | **Aplicação não sobe** |

### Como rodar em cada ambiente

```bash
# Desenvolvimento (padrão — é o que você usa no dia a dia):
cd backend
mvn spring-boot:run
#   equivalente a: mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Produção (quando/se o sistema for publicado):
mvn clean package
java -jar target/backend-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

> **No dia a dia, nada muda para quem desenvolve:** basta rodar
> `mvn spring-boot:run` e a aplicação sobe em `dev`. O profile `prod` fica
> **pronto e documentado** para o futuro, mas não é usado enquanto o projeto
> roda localmente.

### Variáveis de ambiente usadas em produção

Em `prod`, segredos e configurações sensíveis **não ficam no código** — são
lidos de variáveis de ambiente definidas no servidor:

| Variável | Para quê | Exemplo |
|----------|----------|---------|
| `DB_URL` | URL de conexão do banco | `jdbc:postgresql://host:5432/aera` |
| `DB_USERNAME` | Usuário do banco | `aera_app` |
| `DB_PASSWORD` | Senha do banco | (secreta) |
| `APP_CORS_ALLOWED_ORIGINS` | Domínios do frontend autorizados (separados por vírgula, **nunca** `*`) | `https://aera.com.br` |
| `APP_ADMIN_EMAIL` / `APP_ADMIN_PASSWORD` | Primeiro administrador (ver "Autenticação") | `ti@aera.com.br` / (secreta) |

> **Nota sobre o schema em produção:** hoje o `prod` usa
> `spring.jpa.hibernate.ddl-auto=update` (o Hibernate cria/atualiza as tabelas),
> porque o grupo ainda não adotou um banco definitivo nem *migrations*. Quando
> isso acontecer (ex.: Flyway/Liquibase), o recomendado é trocar para
> `validate` — mais seguro, pois o Hibernate apenas confere o schema sem
> alterá-lo. Isso está comentado no próprio `application-prod.properties`.

---

## Autenticação e controle de acesso

O sistema é **restrito aos membros da instituição**: toda a API exige login,
exceto `GET /api/auth/csrf` e `POST /api/auth/login`. Não existe cadastro
público. Quem cria as contas é um administrador.

### Como funciona

- **Sessão no servidor (Spring Security).** Após o login, o navegador recebe o
  cookie `JSESSIONID` com `HttpOnly` (o JavaScript não consegue lê-lo) e
  `SameSite=Lax`. Em produção, o cookie também é `Secure` (só trafega por HTTPS).
  A sessão expira após **30 minutos** sem uso.
- **CSRF.** Toda requisição de escrita (POST/PATCH/PUT/DELETE) precisa do header
  `X-XSRF-TOKEN`, obtido em `GET /api/auth/csrf`. O `frontend/src/services/http.ts`
  faz isso sozinho.
- **Senhas** são guardadas só como hash **BCrypt** (custo 12). Regras: mínimo de
  12 e máximo de 64 caracteres, sem senhas óbvias e sem conter o nome ou o
  e-mail. Recomendamos frases-senha (ex.: "meu cachorro adora surfar").
- **Limite de tentativas.** Após 5 erros seguidos, o e-mail fica bloqueado por
  15 minutos (HTTP 429). Há também um limite por IP.
- **Senha temporária.** Contas criadas ou com senha redefinida pelo admin precisam
  trocar a senha no primeiro acesso. Até lá, a API só libera a troca de senha.
- **Mudanças valem na hora.** Desativar um usuário, trocar o perfil dele ou
  redefinir a senha encerra todas as sessões abertas dessa pessoa.
- **Auditoria básica.** Logins, falhas de login e alterações de usuários são
  registrados no log com o prefixo `AUDIT` (sem senhas).

### Perfis

| Perfil | Alunos | Patrimônio | Financeiro | Gerenciar usuários |
|--------|--------|------------|------------|--------------------|
| `ADMIN` | ler e editar | ler e editar | ler e editar | sim |
| `SECRETARIA` | ler e editar | ler e editar | não | não |
| `FINANCEIRO` | somente leitura | não | ler e editar | não |

As regras ficam em `backend/.../auth/security/SecurityConfig.java`. **Rotas não
listadas são negadas** (`403`). Ao criar um endpoint novo, adicione a regra
dele lá. O frontend tem um espelho dessas regras em
`frontend/src/utils/permissions.ts`, usado apenas para esconder menus e
botões: **quem protege os dados é o backend**.

### Primeiro administrador

Quando o banco não tem nenhum usuário, o backend cria um ADMIN a partir de
variáveis de ambiente:

| Variável | Para quê |
|----------|----------|
| `APP_ADMIN_EMAIL` | E-mail do primeiro admin (em dev, o padrão é `admin@aera.local`) |
| `APP_ADMIN_PASSWORD` | Senha do primeiro admin (segue as regras de senha) |
| `APP_ADMIN_NAME` | Nome exibido (opcional, padrão `Administrador`) |

- **Em dev**, sem `APP_ADMIN_PASSWORD`, o backend gera uma senha aleatória e a
  mostra **no console** ao subir (procure por "Administrador inicial criado").
  Como o H2 é zerado a cada reinício, isso se repete toda vez. Para usar sempre
  a mesma senha local:
  ```bash
  APP_ADMIN_PASSWORD='uma frase longa so sua' mvn spring-boot:run
  ```
- **Em prod**, sem essas variáveis e sem usuários no banco, a aplicação **não
  sobe**, de propósito. Nunca há senha padrão no código.
- **Em prod**, a senha de `APP_ADMIN_PASSWORD` vale **só para o primeiro
  acesso**: o admin é obrigado a criar a própria senha ao entrar. Assim, quem
  configurou o servidor não fica sabendo a senha definitiva. Em dev, com
  `APP_ADMIN_PASSWORD` definido, a troca não é exigida, porque o H2 é zerado a
  cada reinício (propriedade `app.security.bootstrap-admin.require-password-change`).

Os demais membros são cadastrados pelo admin em **Configurações → Usuários**,
com uma senha temporária. Repasse essa senha por um canal seguro (pessoalmente
ou por mensagem direta, nunca em grupo).

### Endpoints de autenticação

| Método e rota | Acesso | Descrição |
|---------------|--------|-----------|
| `GET /auth/csrf` | público | Token CSRF |
| `POST /auth/login` | público | `{ email, password }` → usuário logado |
| `POST /auth/logout` | logado | Encerra a sessão (204) |
| `GET /auth/me` | logado | Usuário da sessão atual |
| `PATCH /auth/senha` | logado | `{ currentPassword, newPassword }` |
| `GET /usuarios` | ADMIN | Lista usuários |
| `POST /usuarios` | ADMIN | `{ name, email, role, temporaryPassword }` |
| `PATCH /usuarios/{id}` | ADMIN | `{ name?, role?, active? }` (não há exclusão, só desativação) |
| `POST /usuarios/{id}/redefinir-senha` | ADMIN | `{ temporaryPassword }` |

### Antes de publicar em produção

- Servir **sempre com HTTPS**. Sem HTTPS, o cookie `Secure` não é enviado e
  ninguém consegue logar.
- Servir frontend e API **no mesmo domínio** (ex.: `aera.org.br` e
  `aera.org.br/api`, via proxy reverso). Com isso, o CORS nem entra em ação.
- Atrás de um proxy reverso, habilitar `server.forward-headers-strategy=native`
  (comentado em `application-prod.properties`) para o limite de tentativas usar
  o IP real.
- Os contadores de tentativas e as sessões ficam **em memória**: funciona com
  uma instância do backend. Com mais de uma, será preciso Spring Session
  (JDBC/Redis).
- O console do H2 só existe em dev e exige login de ADMIN.

### 2. Frontend (React + Vite)

```bash
cd frontend
npm install                 # só na primeira vez (ou quando mudar dependências)
cp .env.example .env        # opcional por enquanto (ver nota abaixo)
npm run dev                 # inicia o servidor de desenvolvimento
```

A interface ficará disponível em `http://localhost:5173`.

> **Sobre o `.env`:** use `VITE_API_BASE_URL=/api` (é também o padrão se o
> `.env` não existir). Em dev, o **proxy do Vite** (`vite.config.ts`) repassa
> `/api` para o backend em `http://127.0.0.1:8080`. Assim, frontend e API ficam
> na mesma origem e o cookie de login funciona. **Não aponte para
> `http://127.0.0.1:8080/api` acessando o front por `localhost:5173`**:
> `localhost` e `127.0.0.1` são "sites" diferentes para o navegador, e o cookie
> de sessão (`SameSite=Lax`) não é enviado. O login parece funcionar, mas toda
> chamada seguinte volta 401.

---

## Variáveis de ambiente (frontend)

O arquivo `.env` **não é versionado** (fica só na sua máquina). Use o
`.env.example` como modelo:

```env
# URL base da API backend (o proxy do Vite repassa /api para o backend)
VITE_API_BASE_URL=/api
```

No Vite, apenas variáveis com o prefixo `VITE_` ficam disponíveis no código do
frontend. Por isso **não coloque segredos** (senhas, tokens) aqui — tudo que vai
para o frontend é embutido no build e fica visível no navegador.

---

## Estado atual do projeto

- [x] Estrutura do monorepo (frontend/ + backend/)
- [x] Frontend React + Vite funcional
- [x] Backend Spring Boot inicializável (Spring Web + Validation + Data JPA + Security)
- [x] **Banco de dados (desenvolvimento)**: H2 em memória, já ativo via Spring
      Data JPA. Decisão **temporária** do grupo enquanto o banco definitivo
      (PostgreSQL/MySQL) não é escolhido. Como usamos JPA, a migração futura
      exige apenas trocar o driver no `pom.xml` e ajustar o datasource.
- [x] **Ambientes separados (profiles dev/prod)** — ver seção acima.
- [x] **Módulo Patrimônio / Materiais**: CRUD completo implementado e integrado
      ao frontend (listar, filtrar, paginar, detalhar, criar, editar, alterar
      situação, excluir) + endpoint de resumo para o Dashboard.
- [x] Módulo Alunos: CRUD integrado ao frontend.
- [ ] Módulo Financeiro (a implementar)
- [x] **Autenticação/Autorização**: login por sessão (Spring Security), perfis
      ADMIN/SECRETARIA/FINANCEIRO e gestão de usuários (ver seção
      "Autenticação e controle de acesso").
- [ ] Upload de foto no Patrimônio: previsto no frontend, **em stand-by** no
      backend (o cadastro funciona com os demais campos).

### Contrato de API previsto (definido pelo frontend)

Os endpoints que o backend precisará expor (ver `frontend/src/services/`):

| Recurso        | Métodos               | Status |
|----------------|-----------------------|--------|
| `/patrimonio`  | GET, POST, PATCH, DELETE | ✅ implementado |
| `/patrimonio/{id}` | GET, PATCH, DELETE | ✅ implementado |
| `/patrimonio/resumo` | GET             | ✅ implementado |
| `/alunos`      | GET, POST, PATCH, DELETE | ✅ implementado |
| `/auth/*`, `/usuarios` | ver "Autenticação" | ✅ implementado |
| `/visao-geral` | GET                   | a implementar (o Dashboard já consome `/patrimonio/resumo`) |
| `/financeiro/resumo`        | GET      | a implementar |
| `/financeiro/movimentacoes` | GET, POST | a implementar |

---

## Divisão da equipe

- **Frontend:** 2 integrantes
- **Backend:** 3 integrantes (incluindo responsável pela integração)
