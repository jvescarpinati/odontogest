-- US08: Alertas de retorno e manutenções periódicas (PostgreSQL)
-- O Hibernate (ddl-auto=update) cria estas estruturas automaticamente;
-- o script fica como documentação e para criação manual do banco.

-- Plano ortodôntico (aparelho): exige manutenção periódica.
ALTER TABLE plano_tratamento
    ADD COLUMN IF NOT EXISTS ortodontico BOOLEAN NOT NULL DEFAULT FALSE;

-- Consulta otimizada da "última consulta realizada" por paciente:
--   SELECT p.id, MAX(a.data_hora_inicio)
--   FROM paciente p LEFT JOIN agendamento a
--        ON a.paciente_id = p.id AND a.status = 'REALIZADA'
--   WHERE p.ativo
--   GROUP BY p.id
--   HAVING MAX(a.data_hora_inicio) IS NULL OR MAX(a.data_hora_inicio) < :limite;
-- O índice composto abaixo permite ao PostgreSQL achar o MAX de cada paciente
-- direto no índice, sem ler a tabela inteira de agendamentos.
CREATE INDEX IF NOT EXISTS idx_agendamento_paciente_status_data
    ON agendamento (paciente_id, status, data_hora_inicio);

-- Registro dos contatos da recepção com o paciente
CREATE TABLE IF NOT EXISTS contato_retorno (
    id              BIGSERIAL     PRIMARY KEY,
    paciente_id     BIGINT        NOT NULL REFERENCES paciente(id),
    status          VARCHAR(20)   NOT NULL,
    observacao      VARCHAR(500)  NULL,
    registrado_em   TIMESTAMP     NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_contato_status CHECK (status IN ('CONTATADO', 'NAO_ATENDEU', 'AGENDADO'))
);

-- Último contato de cada paciente
CREATE INDEX IF NOT EXISTS idx_contato_paciente_data
    ON contato_retorno (paciente_id, registrado_em);
