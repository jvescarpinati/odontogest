-- US05: Acompanhamento do progresso e evolução clínica do tratamento (PostgreSQL)
-- O Hibernate (ddl-auto=update) cria estas estruturas automaticamente;
-- o script fica como documentação e para criação manual do banco.

-- Data em que a etapa foi concluída (NULL enquanto pendente).
ALTER TABLE etapa_tratamento
    ADD COLUMN IF NOT EXISTS concluida_em TIMESTAMP NULL;

-- Diário clínico: uma nota de evolução por etapa concluída.
CREATE TABLE IF NOT EXISTS evolucao_clinica (
    id             BIGSERIAL  PRIMARY KEY,
    plano_id       BIGINT     NOT NULL REFERENCES plano_tratamento(id),
    etapa_id       BIGINT     NOT NULL REFERENCES etapa_tratamento(id),
    texto          TEXT       NULL,        -- observações em texto livre (opcional)
    registrada_em  TIMESTAMP  NOT NULL DEFAULT NOW()
);

-- Linha do tempo do prontuário: evoluções de um plano em ordem cronológica.
CREATE INDEX IF NOT EXISTS idx_evolucao_plano_data
    ON evolucao_clinica (plano_id, registrada_em);
