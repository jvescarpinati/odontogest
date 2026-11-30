-- US06: Financeiro do plano de tratamento, parcelas e baixa de pagamento (PostgreSQL)
-- O Hibernate (ddl-auto=update) cria estas estruturas automaticamente;
-- o script fica como documentação e para criação manual do banco.

-- Valor total e desconto (em reais). NULL enquanto o financeiro não for definido.
ALTER TABLE plano_tratamento
    ADD COLUMN IF NOT EXISTS valor_total NUMERIC(12,2) NULL,
    ADD COLUMN IF NOT EXISTS desconto    NUMERIC(12,2) NULL;

-- Parcelas do plano. "Em atraso" não é gravado: é calculado a partir do vencimento.
-- Obs.: não há UNIQUE (plano_id, numero) de propósito. Ao redefinir o financeiro,
-- o Hibernate faz os INSERTs antes dos DELETEs das parcelas antigas.
CREATE TABLE IF NOT EXISTS parcela_pagamento (
    id              BIGSERIAL      PRIMARY KEY,
    plano_id        BIGINT         NOT NULL REFERENCES plano_tratamento(id),
    numero          INTEGER        NOT NULL,
    valor           NUMERIC(12,2)  NOT NULL,
    vencimento      DATE           NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'PENDENTE',
    forma_pagamento VARCHAR(20)    NULL,
    data_baixa      DATE           NULL,

    CONSTRAINT chk_parcela_status
        CHECK (status IN ('PENDENTE', 'PAGO')),

    CONSTRAINT chk_parcela_forma
        CHECK (forma_pagamento IN ('DINHEIRO', 'CARTAO', 'PIX', 'BOLETO')),

    -- Parcela paga tem forma e data da baixa; pendente não tem.
    CONSTRAINT chk_parcela_baixa
        CHECK (
            (status = 'PAGO'     AND forma_pagamento IS NOT NULL AND data_baixa IS NOT NULL)
         OR (status = 'PENDENTE' AND forma_pagamento IS NULL     AND data_baixa IS NULL)
        )
);

-- Ficha financeira: parcelas de um plano em ordem de vencimento
CREATE INDEX IF NOT EXISTS idx_parcela_plano_vencimento
    ON parcela_pagamento (plano_id, vencimento);

-- Inadimplência: parcelas pendentes (consulta de atrasos)
CREATE INDEX IF NOT EXISTS idx_parcela_pendente_vencimento
    ON parcela_pagamento (vencimento)
    WHERE status = 'PENDENTE';
