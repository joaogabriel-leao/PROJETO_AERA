# Integração de alunos com Google Sheets

A integração consulta uma planilha privada usando a conta de serviço e o escopo
`https://www.googleapis.com/auth/spreadsheets.readonly`. Usa somente GET na API
Sheets, `RestClient` do Spring e `google-auth-library-oauth2-http:1.58.0`.
Não cria endpoints nem escreve na planilha. Usa o serviço de cadastro existente;
a atualização de saúde acrescenta apenas campos opcionais aos contratos do aluno.

## Ativação externa

Desabilitada por padrão. A configuração só é carregada quando o profile `dev`
está ativo, `prod` está ausente e a flag abaixo vale `true`. Os exemplos contêm
somente placeholders; configure os valores reais na sessão PowerShell do backend.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'dev'
$env:GOOGLE_APPLICATION_CREDENTIALS = 'C:\credenciais\conta-servico.json'
$env:AERA_ALUNOS_SHEETS_SPREADSHEET_ID = '<ID da planilha de teste>'
$env:AERA_ALUNOS_SHEETS_SHEET_ID = '<gid da aba>'
$env:AERA_ALUNOS_SHEETS_INTERVAL_MS = '60000'
$env:AERA_ALUNOS_SHEETS_ENABLED = 'false'
```

O caminho da credencial deve ser externo ao repositório. A biblioteca lê a chave
somente para autenticar; seu conteúdo e os tokens não são impressos. As variáveis
não são gravadas globalmente no Windows. Intervalo padrão: 60000 ms; mínimo: 1000 ms.
A primeira execução ocorre após um intervalo, e a próxima após o término da anterior.
Timeout da conexão HTTP com Sheets: 10 s; timeout de leitura: 30 s.

## Inspecionar aba e cabeçalhos sem importar respostas

Na pasta `backend`, após configurar as três variáveis de credencial/planilha/aba:

```powershell
mvn '-DskipTests' package
java '-Dloader.main=br.com.aera.backend.alunos.integration.SheetsSchemaInspector' -cp .\target\backend-0.0.1-SNAPSHOT.jar org.springframework.boot.loader.launch.PropertiesLauncher
```

O inspetor não inicia Spring nem acessa o banco. Consulta metadados, resolve o
título pelo gid e lê somente a primeira linha. Imprime título e cabeçalhos,
nunca linhas de respostas. A primeira linha deve conter exclusivamente títulos
das perguntas, sem dados pessoais.

## Mapeamento

Os cabeçalhos são identificados por nome, independentemente da ordem, acentos,
maiúsculas, espaços e pontuação. Cabeçalhos obrigatórios ausentes ou ambíguos
impedem a rodada inteira, sem importar parcialmente com colunas trocadas.

| Cabeçalho | Destino |
| --- | --- |
| Carimbo de data/hora (ou Timestamp, Data e hora) | Identificação da resposta |
| Nome completo (ou Nome completo do aluno) | fullName |
| Data de nascimento (ou Data de nascimento do aluno) | birthDate |
| E-mail (ou Email, Endereço de e-mail) | email |
| Telefone (ou Telefone de contato, Telefone do aluno) | phone |
| Sexo | sex |
| Nome do responsável (ou Nome completo do responsável; aceita sufixo “Para menores de idade” entre parênteses) | guardianName |
| Telefone do responsável (aceita sufixo “Para menores de idade” entre parênteses) | guardianPhone |

Cada resposta recebe `ATIVO`, provisoriamente para desenvolvimento.
Datas são solicitadas como `FORMATTED_VALUE` e interpretadas estritamente em
`yyyy-MM-dd` ou `d/M/uuuu`. A planilha deve usar datas compatíveis com esses formatos.
Não há conversão de timestamp para data de nascimento nem uso de números seriais.
Telefones perdem separadores conhecidos; prefixo 55 é removido somente se houver
13 dígitos. Não se inventam DDD ou dígitos para adequar números inválidos.

O `StudentService.create` é chamado por transação, preservando Bean Validation e
as regras atuais: nome, nascimento, sexo, telefone e situação obrigatórios; menores
de 18 anos exigem nome e telefone do responsável. E-mail continua opcional. Registros
incompletos ficam inválidos e não geram aluno parcial. Corrigir a mesma resposta
permite nova tentativa na próxima rodada. Todos os cabeçalhos acima devem existir,
mesmo quando uma determinada célula puder ficar vazia.

### Perguntas opcionais de saúde e alimentação

O Forms foi atualizado manualmente com somente estas três perguntas. O mapper
reconhece os títulos completos abaixo, com a mesma normalização de acentos,
caixa, espaços e pontuação usada nos cabeçalhos anteriores:

| Título da pergunta | Destino |
| --- | --- |
| O aluno possui alguma alergia? Se sim, qual? | allergies |
| O aluno possui alguma intolerância ou restrição alimentar? Se sim, qual? | foodRestrictions |
| O aluno possui alguma deficiência? Se sim, qual? | disability |

As três colunas são opcionais: planilhas anteriores sem nenhuma delas e
planilhas com apenas parte delas continuam compatíveis. Células vazias, só
com espaços ou ausentes ao final de linhas antigas viram `null`. Respostas
explícitas como “Não possui” são preservadas como texto, sem inferir uma condição
a partir de uma resposta vazia. Cabeçalhos opcionais reconhecidos duplicados
continuam sendo rejeitados como ambíguos.

Cada resposta aceita no máximo **255 caracteres**, após remover espaços externos
na leitura. Recomenda-se configurar o mesmo limite no Forms. Uma resposta com
256 caracteres torna a linha `INVALID`, sem criar cadastro parcial nem truncar
informação; sua correção permite nova tentativa na próxima rodada. As demais
validações obrigatórias e as regras para responsáveis de menores permanecem.

`disability` é um campo próprio, opcional, persistido em coluna de até 255
caracteres. Está disponível na criação, edição, ficha detalhada e limpeza por
`clearFields`. O schema segue o mecanismo JPA existente; nenhuma migration ou
configuração de banco foi adicionada. `physicalLimitations` permanece independente
e não é preenchido por nenhuma dessas perguntas. Não foi adicionada pergunta
sobre limitações físicas.

### Compatibilidade e privacidade dos novos campos

As chaves da resposta (origem e carimbo) e da identidade (nome e nascimento)
permanecem iguais. O hash de conteúdo preserva o formato anterior quando as três
respostas estão vazias ou ausentes; respostas opcionais preenchidas participam
da comparação de conteúdo, inclusive na detecção de carimbos ambíguos. Sem
carimbo, alterações no conteúdo continuam podendo produzir outro registro
inválido, como já ocorria com os campos anteriores.

`PROCESSED` e `DUPLICATE` continuam concluídos: preencher ou alterar essas colunas
posteriormente não atualiza alunos já importados. Novo envio da mesma identidade
também não complementa o cadastro. Para esses casos, use a edição administrativa
do aluno; não apague o histórico para forçar reimportação. Exclusões deliberadas
continuam protegidas enquanto o histórico persistir. O intervalo padrão continua
em 60 segundos, com as mesmas condições de ativação e permissões.

`disability` não integra listagem resumida, dashboard nem Excel geral. A política
de exportação anterior foi preservada: o Excel continua incluindo `allergies`,
`physicalLimitations` e `foodRestrictions` para ADMIN e SECRETARIA. A ficha
detalhada usa as permissões administrativas existentes; não foi criado um novo
perfil ou permissão. Logs continuam sem respostas ou informações de saúde.

Os testes da atualização usam exclusivamente dados fictícios e chamadas Google
simuladas. Cobrem respostas completas, vazias e parciais, adultos e menores,
planilhas anteriores, reordenação de colunas, limites 255/256, persistência,
edição, limpeza, deduplicação, reprocessamento e exclusões. A contagem de testes
na seção histórica abaixo se refere à implementação original da integração.

Validação desta atualização: suíte completa do backend com `clean verify`, Java
21, integração explicitamente desabilitada, SQL sem impressão e banco H2 em
memória isolado: **255 testes, zero falhas, zero erros, zero ignorados**. Build do
frontend com `npm run build` (TypeScript + Vite) concluído com sucesso. Nenhuma
sincronização real ou inspeção autenticada da planilha foi executada nesta etapa.

## Idempotência, concorrência e exclusões

A tabela nova `student_sheet_imports` guarda apenas hashes, UUID do aluno,
resultado, instante e contador de tentativas. Não guarda as respostas pessoais.
Estados: `PROCESSED`, `DUPLICATE`, `INVALID`, `TRANSIENT_FAILURE`; `PROCESSING`
existe apenas dentro da transação de importação. Hashes são dados pseudonimizados,
não uma garantia de anonimização contra ataques de dicionário.

* Chave da resposta: SHA-256 com componentes delimitados por tamanho, combinando
  ID da planilha, gid e carimbo original da resposta. Não usa número da linha.
* Chave única adicional: SHA-256 de nome normalizado (NFKC, espaços e caixa) e
  nascimento ISO, para impedir novos envios da mesma identidade na importação.
* Respostas sem carimbo recebem registro `INVALID` identificado pelo hash da origem
  e conteúdo. Carimbos iguais com conteúdos diferentes na mesma leitura são
  classificados `AMBIGUOUS`, não importados e contados no log agregado.
* Reserva das chaves, criação pelo StudentService e conclusão são atômicas.
  Restrições únicas no banco e bloqueio de registros existentes protegem contra
  concorrência entre instâncias. Uma corrida de unicidade é retomada na rodada seguinte.
* Após rollback, falhas de validação/transitórias são registradas em outra transação.
  Falha de uma linha não interrompe as seguintes. Falhas HTTP, rede e credencial
  são retomadas na próxima rodada; não há repetição imediata ilimitada.
* O histórico não tem FK ou cascade para o aluno. Excluir pelo CRUD não apaga o
  registro `PROCESSED`, nem sua chave de identidade. O sincronizador não recria
  o aluno a partir da mesma resposta ou de novo envio com a mesma identidade.
* Respostas concluídas não atualizam automaticamente cadastros. Alterações continuam
  sendo feitas no CRUD da equipe. Inválidos são reavaliados a cada rodada, permitindo
  correção dos dados de origem; nenhuma mensagem de validação com valores é logada.

### Limitações que exigem operação consciente

O Sheets não fornece aqui um ID imutável de resposta do Forms. Alterar o carimbo,
o ID da origem e também nome/nascimento pode produzir uma identidade nova; a
proteção não cobre essa adulteração. Preserve o carimbo e o conteúdo original da aba
de respostas. Mudar formato/localidade do carimbo também pode mudar a chave.
Colisões de timestamp detectadas na mesma leitura exigem revisão humana; não há
decisão automática de qual pessoa corresponde ao carimbo. Uma colisão que apareça
em leituras diferentes pode ser tratada como resposta já processada.

Homônimos com a mesma data de nascimento são conservadoramente tratados como
duplicatas e exigem revisão humana. O nome normalizado e nascimento não substituem
um identificador institucional. Não há reconciliação automática com alunos criados
manualmente antes da importação. Uma identidade modificada pode escapar da deduplicação.
Não apague o histórico para tentar corrigir esse caso sem revisão.

A leitura carrega toda a aba e repassa inválidos a cada rodada; para volumes maiores,
planeje paginação/limites, filas, backoff e monitoramento conforme a instituição.
O registro de importação não é um histórico completo de todas as revisões.

## Validar localmente usando somente dados fictícios

1. Execute `mvn clean verify` com a integração desabilitada. A suíte não acessa Google.
2. Crie uma planilha de testes com os cabeçalhos indicados e compartilhe somente
   para leitura com a conta de serviço. Use adultos e menores inteiramente fictícios.
3. Configure um H2 de desenvolvimento isolado, por sessão:

   ```powershell
   $env:SPRING_DATASOURCE_URL = 'jdbc:h2:mem:aera_sheets_local;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE'
   $env:SPRING_DATASOURCE_USERNAME = 'sa'
   $env:SPRING_DATASOURCE_PASSWORD = ''
   $env:AERA_ALUNOS_SHEETS_ENABLED = 'true'
   mvn spring-boot:run '-Dspring-boot.run.profiles=dev'
   ```

4. Aguarde 60 s e consulte o CRUD autenticado. Os logs exibem somente contagens de
   resultados, sem nomes, telefones, e-mails, células, tokens, chaves ou corpos HTTP.
5. Valide: adulto válido; menor sem responsável recusado; correção do menor; rodada
   repetida sem duplicação; novo envio com mesma identidade; exclusão deliberada sem
   recriação; resposta inválida seguida de válida; indisponibilidade e recuperação.
6. Para interromper, encerre o processo ou reinicie com a flag `false`.

O schema é criado pelo mecanismo JPA já existente. Nenhum datasource ou configuração
compartilhada é modificado por esta implementação. **H2 em memória não garante
persistência após reinicialização**: alunos e histórico desaparecem; a próxima
execução poderá importar novamente, inclusive registros anteriormente excluídos.
A proteção de exclusões vale enquanto o histórico persistir. Uso com dados reais
depende do banco persistente, migrations, controle de acesso e configuração
definitiva aprovados pela instituição. Não habilite a planilha real para testes.

## Validação da implementação original

Suíte completa executada com `clean verify`, Java 21, perfil dev, integração
desabilitada e H2 de validação isolado: **231 testes, zero falhas, zero erros,
zero ignorados**. São os 211 testes existentes mais 20 testes novos de integração.
As chamadas HTTP são simuladas nos testes; nenhum teste lê respostas reais.
A autenticação Google e a compatibilidade do mapeamento também foram verificadas
por inspeção somente de metadados e cabeçalhos, sem iniciar o banco ou importar alunos.

Arquivos adicionados em `backend/src/main/java/br/com/aera/backend/alunos/integration`:
`SheetsIntegrationConfig`, `SheetsClient`, `SheetsAccessException`,
`SheetsSchemaInspector`, `SheetRowMapper`, `SheetsSynchronizer`,
`StudentImportProcessor`, `ImportRecord` e `ImportRecordRepository`.
Testes adicionados no pacote correspondente em `src/test/java`:
`SheetRowMapperTest`, `SheetsClientTest`, `SheetsSynchronizerTest` e
`StudentImportProcessorTest`. O único arquivo de código/configuração existente
modificado foi `backend/pom.xml`, com a dependência expressamente autorizada.
