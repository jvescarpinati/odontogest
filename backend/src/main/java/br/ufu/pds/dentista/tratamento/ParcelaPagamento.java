package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.common.ConflitoException;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

/** US06: uma parcela do pagamento de um plano de tratamento. */
@Entity
@Table(name = "parcela_pagamento")
public class ParcelaPagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "plano_id", nullable = false)
    private PlanoTratamento plano;

    @Column(nullable = false)
    private Integer numero;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate vencimento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusParcela status = StatusParcela.PENDENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", length = 20)
    private FormaPagamento formaPagamento;

    @Column(name = "data_baixa")
    private LocalDate dataBaixa;

    protected ParcelaPagamento() {}

    ParcelaPagamento(
            PlanoTratamento plano,
            int numero,
            BigDecimal valor,
            LocalDate vencimento) {

        this.plano = plano;
        this.numero = numero;
        this.valor = valor;
        this.vencimento = vencimento;
    }

    /** US06: registra o pagamento (baixa) da parcela. */
    void darBaixa(FormaPagamento forma, LocalDate dataPagamento, LocalDate hoje) {
        if (isPaga()) {
            throw new ConflitoException("Esta parcela já foi paga.");
        }
        if (forma == null) {
            throw new IllegalArgumentException("A forma de pagamento é obrigatória.");
        }
        if (dataPagamento == null) {
            throw new IllegalArgumentException("A data da baixa é obrigatória.");
        }
        if (dataPagamento.isAfter(hoje)) {
            throw new IllegalArgumentException("A data da baixa não pode estar no futuro.");
        }

        this.status = StatusParcela.PAGO;
        this.formaPagamento = forma;
        this.dataBaixa = dataPagamento;
    }

    public boolean isPaga() {
        return status == StatusParcela.PAGO;
    }

    /** US06: pendente com vencimento anterior à data de referência. */
    public boolean isEmAtraso(LocalDate hoje) {
        return !isPaga() && vencimento.isBefore(hoje);
    }

    public Long getId() { return id; }
    public Integer getNumero() { return numero; }
    public BigDecimal getValor() { return valor; }
    public LocalDate getVencimento() { return vencimento; }
    public StatusParcela getStatus() { return status; }
    public FormaPagamento getFormaPagamento() { return formaPagamento; }
    public LocalDate getDataBaixa() { return dataBaixa; }
}
