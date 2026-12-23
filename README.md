# Mensalli

**Gestão de alunos e cobrança recorrente para pequenos negócios**: personal trainers, academias e estúdios, escolinhas, professores particulares.

O Mensalli gera a mensalidade de cada aluno automaticamente, emite a cobrança por **Pix ou boleto** via [Asaas](https://www.asaas.com), dá **baixa automática** quando o pagamento cai (webhook) e mostra no painel quem está em dia e quem está devendo. Também tem um botão para mandar a cobrança pelo WhatsApp.

![Visão geral](docs/dashboard.png)
![Cobranças](docs/cobrancas.png)
![Acesso](docs/login.png)
![Lembretes](docs/lembretes.png)
![Matrícula pelo link](docs/matricula.png)
![No celular](docs/mobile.png)

> Screenshots com dados fictícios.

## Funcionalidades

- **Multi-tenant**: cada negócio tem a própria conta, isolada por `tenant_id` em todas as consultas
- **Planos** mensais, trimestrais, semestrais ou anuais
- **Alunos e assinaturas**, com dia de vencimento e forma de pagamento (Pix, boleto ou escolha do aluno)
- **Rotina diária** que gera as cobranças dos próximos dias, marca as vencidas e reenvia ao Asaas o que falhou
- **Integração com o Asaas** usando a conta do próprio cliente, com chave de API criptografada (AES-256-GCM)
- **Webhook idempotente**: o mesmo evento nunca é processado duas vezes
- **Modo manual**: funciona sem Asaas, com baixa manual para quem pagou em dinheiro ou Pix direto
- **Painel** com recebido no mês, a receber, em atraso e lista de inadimplentes
- **Cobrança por WhatsApp** com mensagem pronta e link da fatura
- **Link de matrícula**: página pública onde o próprio aluno escolhe o plano, preenche os dados (com consentimento LGPD) e já recebe a primeira cobrança
- **Importação de planilha** (.xlsx ou .csv): colunas detectadas pelo cabeçalho, prévia, vínculo com planos e relatório por linha; o arquivo é lido no navegador
- **Régua de cobrança por e-mail**: lembrete antes do vencimento, no dia, dois avisos de atraso e recibo de pagamento, com prévia do e-mail e histórico de envios
- **App instalável no celular (PWA)**: ícone na tela inicial, barra de navegação inferior, listas em cartões e ações em folhas que sobem de baixo

## Arquitetura

```mermaid
flowchart LR
    U[Dono do negócio] -->|React| FE[Frontend<br/>Vite + React + TS]
    FE -->|REST + JWT| API[API<br/>Spring Boot 3.5 / Java 21]
    API --> DB[(PostgreSQL<br/>Flyway)]
    API -->|cria cliente e cobrança| ASAAS[Asaas API v3]
    ASAAS -->|webhook PAYMENT_*| API
    CRON[Agendador diário] --> API
```

### Decisões técnicas

| Decisão | Por quê |
|---|---|
| **Cobrança gravada antes de ir ao Asaas** | O id local vira `externalReference`. Se o Asaas cair, a cobrança fica registrada com o erro visível no painel e pode ser reenviada sem duplicar. |
| **Constraint única `(assinatura_id, competencia)`** | O agendador é idempotente: pode rodar várias vezes, ou em paralelo, sem gerar duas mensalidades no mesmo mês. |
| **Constraint única `(provedor, evento_id)` nos webhooks** | O Asaas reenvia eventos. Cada evento é registrado e processado uma única vez. |
| **Cada cliente usa a própria conta Asaas** | O dinheiro nunca passa pelo Mensalli, o que evita exigências regulatórias de subconta e split no MVP. |
| **Chave de API criptografada com AES-GCM** | Um vazamento do banco não expõe as contas de pagamento dos clientes. |
| **Webhook com token por tenant e comparação em tempo constante** | Cada negócio tem URL e token próprios. `MessageDigest.isEqual` evita ataque de timing. |
| **`PAYMENT_DELETED` só cancela cobrança em aberto** | Uma baixa manual remove a fatura no Asaas, e o evento resultante não pode desfazer o "paga". |
| **Lembrete registrado antes de ser enviado** | A constraint única `(cobrança, etapa, canal)` garante que o aluno nunca recebe o mesmo aviso duas vezes, mesmo com duas execuções ao mesmo tempo. |
| **Recibo enviado depois do commit e fora da requisição** | `@TransactionalEventListener` + `@Async`: o webhook do Asaas responde na hora, mesmo se o servidor de e-mail estiver lento. |
| **Mesmas regras de cadastro em todas as entradas** | `DadosAluno` valida CPF/CNPJ (dígito verificador), e-mail e telefone (aceita +55 e 0 na frente) para o cadastro manual, o link de matrícula e a planilha. |
| **Formulário público protegido** | Limite de 5 tentativas por IP a cada 10 minutos, campo invisível contra robôs, aceite explícito do aluno registrado com data. |
| **Importação linha a linha** | Cada aluno é gravado separado: uma linha com erro não derruba a planilha inteira, e o relatório diz o motivo de cada uma. Duplicados (mesmo CPF, ou mesmo nome com mesmo telefone/e-mail) são pulados. |
| **Regras de calendário numa classe pura** | `CalendarioCobranca` não depende de banco nem de Spring, então é testada com testes unitários simples. |

## Como rodar

**Pré-requisitos:** Java 21, Node 20+ e Docker. Não precisa instalar o Maven: o projeto usa o Maven Wrapper (`mvnw`).

```bash
# 1. Banco + API
docker compose up -d --build

# ou só o banco, rodando a API pela IDE / Maven:
docker compose up -d db
cd backend
./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run

# 2. Frontend
cd frontend
npm install
npm run dev          # http://localhost:5173
```

Crie uma conta na tela inicial, cadastre um plano, um aluno e assine o plano. Se o vencimento cair nos próximos 7 dias, a cobrança aparece na hora.

### Conectando o Asaas (sandbox)

1. Crie uma conta em [sandbox.asaas.com](https://sandbox.asaas.com) e gere uma chave de API.
2. Em **Configurações**, cole a chave, escolha *Sandbox* e salve. A chave é validada antes de ser gravada.
3. No Asaas, em *Integrações → Webhooks*, cadastre a URL e o token mostrados na tela.
   Para receber webhooks em ambiente local, exponha a API com um túnel (ex.: `cloudflared tunnel --url http://localhost:8080`) e defina `MENSALLI_PUBLIC_URL` com a URL do túnel.

### Testando os e-mails da régua (Mailpit)

O Mailpit é uma caixa de entrada falsa: os lembretes chegam nele em vez de irem para os alunos.

```powershell
docker compose up -d db mailpit
cd backend
$env:SPRING_MAIL_HOST="localhost"; $env:SPRING_MAIL_PORT="1025"; $env:SPRING_MAIL_SMTP_AUTH="false"
.\mvnw.cmd spring-boot:run
```

Abra http://localhost:8025 para ver os e-mails. Em **Lembretes → Ver e-mail → Enviar este exemplo para meu e-mail** dá para disparar um na hora. Sem `SPRING_MAIL_HOST`, a régua roda em **modo simulado**: registra o histórico e o log, mas não envia nada.

### Variáveis de ambiente (API)

| Variável | Padrão | Descrição |
|---|---|---|
| `DATABASE_URL` / `DATABASE_USER` / `DATABASE_PASSWORD` | local | Conexão PostgreSQL |
| `MENSALLI_JWT_SECRET` | valor de dev | Segredo HMAC dos tokens (mínimo 32 caracteres) |
| `MENSALLI_CRYPTO_KEY` | valor de dev | Chave AES-256 em Base64 (`openssl rand -base64 32`) |
| `MENSALLI_PUBLIC_URL` | `http://localhost:8080` | URL pública da API (usada na URL do webhook) |
| `MENSALLI_CORS_ORIGINS` | `http://localhost:5173` | Origens do frontend, separadas por vírgula |
| `MENSALLI_DIAS_ANTECEDENCIA` | `7` | Dias antes do vencimento em que a cobrança é gerada |
| `MENSALLI_BILLING_CRON` | `0 0 6 * * *` | Horário da rotina diária (fuso de Brasília) |
| `SPRING_MAIL_HOST` / `_PORT` / `_USERNAME` / `_PASSWORD` | (vazio) | SMTP para os lembretes. Vazio = modo simulado |
| `MENSALLI_MAIL_FROM` | `Mensalli <nao-responda@mensalli.local>` | Remetente. O aluno vê o nome do negócio; as respostas vão para o e-mail do dono |
| `MENSALLI_LEMBRETES_CRON` | `0 0 8 * * *` | Horário da régua de lembretes |

> ⚠️ Em produção, **sempre** defina `MENSALLI_JWT_SECRET` e `MENSALLI_CRYPTO_KEY`. Se trocar a chave de criptografia depois, as chaves do Asaas já salvas deixam de abrir.

## API

| Método | Rota | Descrição |
|---|---|---|
| POST | `/api/auth/registrar` | Cria negócio + usuário dono |
| POST | `/api/auth/login` | Login (retorna JWT) |
| GET | `/api/auth/me` | Usuário logado |
| GET | `/api/dashboard` | Indicadores do mês e inadimplentes |
| GET/POST/PUT | `/api/planos` | Planos |
| GET/POST/PUT | `/api/alunos` | Alunos (`/{id}/desativar`, `/{id}/reativar`) |
| GET/POST | `/api/assinaturas` | Assinaturas (`/{id}/cancelar`) |
| GET | `/api/cobrancas?status=&de=&ate=` | Cobranças por período e status |
| POST | `/api/cobrancas/{id}/pagar-manual` | Baixa manual |
| POST | `/api/cobrancas/{id}/cancelar` | Cancela (também no Asaas) |
| POST | `/api/cobrancas/{id}/sincronizar` | Reenvia ao Asaas |
| POST | `/api/cobrancas/gerar` | Roda a rotina diária agora |
| GET/PUT/DELETE | `/api/configuracao[/asaas]` | Dados do negócio e integração Asaas |
| GET/PUT | `/api/regua` | Configuração da régua de lembretes |
| GET | `/api/regua/previa?etapa=` | Prévia do e-mail de uma etapa |
| POST | `/api/regua/teste?etapa=` | Envia a prévia para o e-mail do usuário |
| GET | `/api/regua/historico` | Últimos 50 lembretes enviados |
| GET/PUT | `/api/matricula` | Link de matrícula do negócio (ligar/desligar) |
| POST | `/api/matricula/novo-link` | Gera um link novo e invalida o anterior |
| GET/POST | `/api/publico/matricula/{codigo}` | Página e envio da matrícula (público, com limite de tentativas) |
| POST | `/api/alunos/importar` | Importa até 1000 alunos, com resultado por linha |
| POST | `/api/webhooks/asaas/{tenantId}` | Webhook do Asaas (público, autenticado por token) |

## Testes

```bash
cd backend
./mvnw test                 # Windows: .\mvnw.cmd test
```

## Roadmap

- [ ] **Pix Automático**: o aluno autoriza uma vez e a mensalidade é debitada sozinha
- [x] Régua de cobrança por e-mail
- [ ] **Lembretes no WhatsApp** pela API oficial, reaproveitando a régua
- [ ] Integrar o **[Relay](https://github.com/SamuelRNeves)**, meu serviço de entrega de webhooks com fila e retry, na entrada dos eventos do Asaas
- [x] Link de matrícula e importação de planilha
- [ ] Área do aluno (ver e pagar faturas)
- [ ] Relatórios de receita por mês e taxa de inadimplência
- [ ] Testes de integração com Testcontainers
- [ ] Migração para Spring Boot 4

---

Feito por **Samuel Neves**: [LinkedIn](https://linkedin.com/in/samuelronevesdev) · [Portfólio](https://samuelneves.vercel.app)
