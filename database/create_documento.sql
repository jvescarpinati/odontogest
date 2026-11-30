-- US07: Documentos emitidos (receitas, atestados e orientações pós-operatórias) (PostgreSQL)
-- O Hibernate (ddl-auto=update) cria esta estrutura automaticamente;
-- o script fica como documentação e para criação manual do banco.
-- O PDF não é armazenado: é gerado na hora a partir destes dados.

CREATE TABLE IF NOT EXISTS documento_emitido (
    id              BIGSERIAL     PRIMARY KEY,
    paciente_id     BIGINT        NOT NULL REFERENCES paciente(id),
    agendamento_id  BIGINT        NULL REFERENCES agendamento(id),   -- consulta de referência (opcional)
    modelo          VARCHAR(40)   NOT NULL,
    texto           TEXT          NOT NULL,
    dentista_nome   VARCHAR(150)  NOT NULL,   -- "fotografia" do responsável na emissão
    dentista_cro    VARCHAR(40)   NOT NULL,
    emitido_em      TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_documento_modelo CHECK (modelo IN (
        'ATESTADO_COMPARECIMENTO', 'RECEITA_SIMPLES',
        'RECEITA_CONTROLE_ESPECIAL', 'ORIENTACOES_POS_OPERATORIAS'))
);

-- Histórico de documentos do paciente (mais recentes primeiro)
CREATE INDEX IF NOT EXISTS idx_documento_paciente_data
    ON documento_emitido (paciente_id, emitido_em);
