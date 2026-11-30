package br.ufu.pds.dentista.tratamento;

/**
 * US06: PENDENTE ou PAGO. "Em atraso" não é um status gravado:
 * é calculado a partir do vencimento (ver ParcelaPagamento#isEmAtraso).
 */
public enum StatusParcela {
    PENDENTE,
    PAGO
}
