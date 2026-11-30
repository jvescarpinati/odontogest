package br.ufu.pds.dentista.tratamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record PlanoTratamentoResponse(
    Long id,
    String titulo,
    Long pacienteId,
    LocalDateTime criadoEm,
    StatusPlanoTratamento status,
    List<EtapaResponse> etapas,
    ProgressoTratamento progresso,
    FinanceiroResponse financeiro,
    boolean ortodontico // US08
) {
    public record EtapaResponse(
        Long id,
        String procedimento,
        Integer ordem,
        StatusEtapa status,
        LocalDateTime concluidaEm
    ) {}

    /** US06: ficha financeira do plano. "financeiro" é null enquanto não definido. */
    public record FinanceiroResponse(
        BigDecimal valorTotal,
        BigDecimal desconto,
        BigDecimal valorFinal,
        int numeroParcelas,
        BigDecimal totalPago,
        BigDecimal totalEmAberto,
        BigDecimal totalEmAtraso,
        List<ParcelaResponse> parcelas
    ) {}

    public record ParcelaResponse(
        Long id,
        Integer numero,
        BigDecimal valor,
        LocalDate vencimento,
        StatusParcela status,
        FormaPagamento formaPagamento,
        LocalDate dataBaixa,
        boolean emAtraso
    ) {}

    public static PlanoTratamentoResponse from(PlanoTratamento plano) {
        return from(plano, LocalDate.now());
    }

    public static PlanoTratamentoResponse from(PlanoTratamento plano, LocalDate hoje) {
        List<EtapaResponse> etapas = plano.getEtapas().stream()
            .sorted(Comparator.comparing(EtapaTratamento::getOrdem))
            .map(e -> new EtapaResponse(
                e.getId(),
                e.getProcedimento(),
                e.getOrdem(),
                e.getStatus(),
                e.getConcluidaEm()
            ))
            .toList();

        return new PlanoTratamentoResponse(
            plano.getId(),
            plano.getTitulo(),
            plano.getPaciente().getId(),
            plano.getCriadoEm(),
            plano.getStatus(),
            etapas,
            plano.calcularProgresso(),
            plano.possuiFinanceiro() ? financeiro(plano, hoje) : null,
            plano.isOrtodontico()
        );
    }

    private static FinanceiroResponse financeiro(PlanoTratamento plano, LocalDate hoje) {
        List<ParcelaResponse> parcelas = plano.getParcelas().stream()
            .sorted(Comparator.comparing(ParcelaPagamento::getNumero))
            .map(p -> new ParcelaResponse(
                p.getId(),
                p.getNumero(),
                p.getValor(),
                p.getVencimento(),
                p.getStatus(),
                p.getFormaPagamento(),
                p.getDataBaixa(),
                p.isEmAtraso(hoje)
            ))
            .toList();

        BigDecimal pago = soma(parcelas, p -> p.status() == StatusParcela.PAGO);
        BigDecimal aberto = soma(parcelas, p -> p.status() == StatusParcela.PENDENTE);
        BigDecimal atrasado = soma(parcelas, ParcelaResponse::emAtraso);

        return new FinanceiroResponse(
            plano.getValorTotal(),
            plano.getDesconto(),
            plano.getValorTotal().subtract(plano.getDesconto()),
            parcelas.size(),
            pago,
            aberto,
            atrasado,
            parcelas
        );
    }

    private static BigDecimal soma(
            List<ParcelaResponse> parcelas,
            java.util.function.Predicate<ParcelaResponse> criterio) {

        return parcelas.stream()
            .filter(criterio)
            .map(ParcelaResponse::valor)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
