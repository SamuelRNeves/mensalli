-- Mensalli — schema inicial (multi-tenant por coluna tenant_id)

CREATE TABLE tenant (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    nome               VARCHAR(120) NOT NULL,
    asaas_api_key_enc  TEXT,
    asaas_ambiente     VARCHAR(20)  NOT NULL DEFAULT 'SANDBOX',
    webhook_token      VARCHAR(64)  NOT NULL,
    criado_em          TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE usuario (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID         NOT NULL REFERENCES tenant (id),
    nome        VARCHAR(120) NOT NULL,
    email       VARCHAR(180) NOT NULL UNIQUE,
    senha_hash  VARCHAR(100) NOT NULL,
    papel       VARCHAR(20)  NOT NULL DEFAULT 'DONO',
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE plano (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id            UUID          NOT NULL REFERENCES tenant (id),
    nome                 VARCHAR(80)   NOT NULL,
    valor                NUMERIC(12,2) NOT NULL CHECK (valor > 0),
    periodicidade_meses  INT           NOT NULL DEFAULT 1 CHECK (periodicidade_meses IN (1, 3, 6, 12)),
    ativo                BOOLEAN       NOT NULL DEFAULT TRUE,
    criado_em            TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_plano_tenant ON plano (tenant_id);

CREATE TABLE aluno (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id          UUID         NOT NULL REFERENCES tenant (id),
    nome               VARCHAR(120) NOT NULL,
    cpf                VARCHAR(14),
    email              VARCHAR(180),
    telefone           VARCHAR(20),
    asaas_customer_id  VARCHAR(60),
    ativo              BOOLEAN      NOT NULL DEFAULT TRUE,
    criado_em          TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_aluno_tenant ON aluno (tenant_id);

CREATE TABLE assinatura (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id        UUID        NOT NULL REFERENCES tenant (id),
    aluno_id         UUID        NOT NULL REFERENCES aluno (id),
    plano_id         UUID        NOT NULL REFERENCES plano (id),
    dia_vencimento   INT         NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 28),
    forma_pagamento  VARCHAR(20) NOT NULL DEFAULT 'INDEFINIDA',
    status           VARCHAR(20) NOT NULL DEFAULT 'ATIVA',
    inicio           DATE        NOT NULL,
    criado_em        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_assinatura_tenant ON assinatura (tenant_id);
-- um aluno só pode ter uma assinatura ativa
CREATE UNIQUE INDEX uq_assinatura_ativa_por_aluno ON assinatura (aluno_id) WHERE status = 'ATIVA';

CREATE TABLE cobranca (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id         UUID          NOT NULL REFERENCES tenant (id),
    assinatura_id     UUID          NOT NULL REFERENCES assinatura (id),
    aluno_id          UUID          NOT NULL REFERENCES aluno (id),
    valor             NUMERIC(12,2) NOT NULL,
    vencimento        DATE          NOT NULL,
    competencia       VARCHAR(7)    NOT NULL, -- formato AAAA-MM
    status            VARCHAR(20)   NOT NULL DEFAULT 'PENDENTE',
    forma_pagamento   VARCHAR(20)   NOT NULL DEFAULT 'INDEFINIDA',
    asaas_payment_id  VARCHAR(60) UNIQUE,
    link_pagamento    TEXT,
    pago_em           TIMESTAMPTZ,
    pagamento_manual  BOOLEAN       NOT NULL DEFAULT FALSE,
    erro_integracao   TEXT,
    criado_em         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    atualizado_em     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- garante idempotência do agendador: uma cobrança por assinatura por competência
    CONSTRAINT uq_cobranca_competencia UNIQUE (assinatura_id, competencia)
);
CREATE INDEX idx_cobranca_tenant_status ON cobranca (tenant_id, status);
CREATE INDEX idx_cobranca_tenant_vencimento ON cobranca (tenant_id, vencimento);

CREATE TABLE webhook_evento (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenant (id),
    provedor     VARCHAR(20)  NOT NULL,
    evento_id    VARCHAR(80)  NOT NULL,
    tipo         VARCHAR(60)  NOT NULL,
    payment_id   VARCHAR(60),
    recebido_em  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- garante idempotência: o mesmo evento nunca é processado duas vezes
    CONSTRAINT uq_webhook_evento UNIQUE (provedor, evento_id)
);
