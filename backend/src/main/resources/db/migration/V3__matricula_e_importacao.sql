-- Link público de matrícula por negócio + origem e consentimento do aluno

ALTER TABLE tenant
    ADD COLUMN matricula_slug  VARCHAR(32),
    ADD COLUMN matricula_ativa BOOLEAN NOT NULL DEFAULT FALSE;

-- negócios já existentes ganham um código de link aleatório
UPDATE tenant SET matricula_slug = substr(md5(random()::text || id::text), 1, 10) WHERE matricula_slug IS NULL;

ALTER TABLE tenant ALTER COLUMN matricula_slug SET NOT NULL;
ALTER TABLE tenant ADD CONSTRAINT uq_tenant_matricula_slug UNIQUE (matricula_slug);

ALTER TABLE aluno
    ADD COLUMN origem          VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    ADD COLUMN consentimento_em TIMESTAMPTZ; -- quando o próprio aluno aceitou o uso dos dados (matrícula pelo link)

CREATE INDEX idx_aluno_tenant_cpf ON aluno (tenant_id, cpf);
