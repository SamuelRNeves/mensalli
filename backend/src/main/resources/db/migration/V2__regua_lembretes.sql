-- Régua de cobrança: configuração por negócio + histórico de notificações

ALTER TABLE tenant
    ADD COLUMN regua_ativa          BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN lembrete_antes_dias  INT     NOT NULL DEFAULT 3 CHECK (lembrete_antes_dias BETWEEN 0 AND 15),
    ADD COLUMN lembrete_no_dia      BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN atraso_dias_1        INT     NOT NULL DEFAULT 3 CHECK (atraso_dias_1 BETWEEN 0 AND 30),
    ADD COLUMN atraso_dias_2        INT     NOT NULL DEFAULT 7 CHECK (atraso_dias_2 BETWEEN 0 AND 60),
    ADD COLUMN recibo_pagamento     BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE notificacao (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id    UUID         NOT NULL REFERENCES tenant (id),
    cobranca_id  UUID         NOT NULL REFERENCES cobranca (id),
    aluno_id     UUID         NOT NULL REFERENCES aluno (id),
    etapa        VARCHAR(20)  NOT NULL,
    canal        VARCHAR(20)  NOT NULL DEFAULT 'EMAIL',
    destino      VARCHAR(180) NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'PENDENTE',
    erro         TEXT,
    criado_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- cada etapa da régua sai no máximo uma vez por cobrança e canal
    CONSTRAINT uq_notificacao_etapa UNIQUE (cobranca_id, etapa, canal)
);
CREATE INDEX idx_notificacao_tenant_data ON notificacao (tenant_id, criado_em DESC);
