-- US04 - SCRUM-33: Tabela de agendamentos (PostgreSQL)
-- Execute depois de create_plano_tratamento.sql.
-- etapa_id é opcional e, quando informado, referencia uma etapa do tratamento (US03).
-- Em um banco que já existe, o Hibernate (ddl-auto=update) adiciona a chave estrangeira,
-- desde que não haja consultas apontando para etapas inexistentes. Para procurá-las:
--   SELECT a.id, a.etapa_id FROM agendamento a
--   LEFT JOIN etapa_tratamento e ON e.id = a.etapa_id
--   WHERE a.etapa_id IS NOT NULL AND e.id IS NULL;

CREATE TABLE IF NOT EXISTS agendamento (
    id              BIGSERIAL       PRIMARY KEY,
    paciente_id     BIGINT          NOT NULL REFERENCES paciente(id),
    etapa_id        BIGINT          NULL
        CONSTRAINT fk_agendamento_etapa REFERENCES etapa_tratamento(id),
    data_hora_inicio TIMESTAMP      NOT NULL,
    data_hora_fim    TIMESTAMP      NOT NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'AGENDADA',
    observacoes     TEXT,
    criado_em       TIMESTAMP       NOT NULL DEFAULT NOW(),
    atualizado_em   TIMESTAMP       NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_agendamento_status
        CHECK (status IN ('AGENDADA', 'CONFIRMADA', 'REALIZADA', 'CANCELADA')),

    CONSTRAINT chk_agendamento_datas
        CHECK (data_hora_fim > data_hora_inicio)
);

-- Trava da agenda: registro único bloqueado (SELECT ... FOR UPDATE) antes de
-- cada alteração, para impedir que agendamentos simultâneos ocupem o mesmo horário.
CREATE TABLE IF NOT EXISTS controle_agenda (
    id BIGINT PRIMARY KEY
);
INSERT INTO controle_agenda (id) VALUES (1) ON CONFLICT DO NOTHING;

-- Índice principal: buscar agendamentos ativos de um paciente ordenados por data
CREATE INDEX IF NOT EXISTS idx_agendamento_paciente_data
    ON agendamento (paciente_id, data_hora_inicio);

-- Índice para a verificação de conflito de horários (consultas por intervalo de tempo)
-- Filtra apenas agendamentos ativos (não cancelados) para verificar sobreposição.
CREATE INDEX IF NOT EXISTS idx_agendamento_intervalo_ativo
    ON agendamento (data_hora_inicio, data_hora_fim)
    WHERE status <> 'CANCELADA';

-- Índice de visão semanal/diária: busca por range de datas (agenda do dia/semana)
CREATE INDEX IF NOT EXISTS idx_agendamento_data_inicio
    ON agendamento (data_hora_inicio);
