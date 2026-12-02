-- US03: Planos de tratamento e suas etapas (PostgreSQL)
-- O Hibernate (ddl-auto=update) cria estas estruturas automaticamente;
-- o script fica como documentação e para criação manual do banco.
-- Execute depois de create_paciente.sql e antes de create_agendamento.sql.
-- As colunas das US05, US06 e US08 são adicionadas pelos scripts dessas histórias.

CREATE TABLE IF NOT EXISTS plano_tratamento (
    id           BIGSERIAL     PRIMARY KEY,
    titulo       VARCHAR(200)  NOT NULL,
    paciente_id  BIGINT        NOT NULL REFERENCES paciente(id),
    status       VARCHAR(30)   NOT NULL DEFAULT 'EM_ELABORACAO',
    criado_em    TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_plano_status
        CHECK (status IN ('EM_ELABORACAO', 'ATIVO', 'CONCLUIDO'))
);

-- Relacionamento 1:N: um plano tem várias etapas.
CREATE TABLE IF NOT EXISTS etapa_tratamento (
    id            BIGSERIAL     PRIMARY KEY,
    plano_id      BIGINT        NOT NULL REFERENCES plano_tratamento(id),
    procedimento  VARCHAR(200)  NOT NULL,
    ordem         INTEGER       NOT NULL,
    status        VARCHAR(20)   NOT NULL DEFAULT 'PENDENTE'
);
