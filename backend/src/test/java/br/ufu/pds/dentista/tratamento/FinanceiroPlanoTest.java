package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.common.ConflitoException;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.paciente.Paciente;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** US06: regras de financeiro do plano (valor, desconto, parcelas, baixa e atraso). */
class FinanceiroPlanoTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 11, 29);

    private static PlanoTratamento novoPlano() {
        return new PlanoTratamento("Reabilitação", mock(Paciente.class));
    }

    /** Simula a persistência: atribui ids sequenciais às parcelas, como faria o banco. */
    private static void persistir(PlanoTratamento plano) {
        long id = 1;
        for (ParcelaPagamento p : plano.getParcelas()) {
            ReflectionTestUtils.setField(p, "id", id++);
        }
    }

    private static List<ParcelaPagamento> parcelasOrdenadas(PlanoTratamento plano) {
        return plano.getParcelas().stream()
            .sorted(Comparator.comparing(ParcelaPagamento::getNumero))
            .toList();
    }

    // DIVISÃO EM PARCELAS

    @Test
    void sobraDeCentavosDeveIrParaPrimeiraParcela() {
        BigDecimal[] valores = PlanoTratamento.dividirEmParcelas(new BigDecimal("1000.00"), 3);

        assertEquals(new BigDecimal("333.34"), valores[0]);
        assertEquals(new BigDecimal("333.33"), valores[1]);
        assertEquals(new BigDecimal("333.33"), valores[2]);
    }

    @Test
    void somaDasParcelasDeveSerIgualAoValorFinal() {
        BigDecimal[] valores = PlanoTratamento.dividirEmParcelas(new BigDecimal("1234.57"), 7);

        BigDecimal soma = BigDecimal.ZERO;
        for (BigDecimal v : valores) soma = soma.add(v);

        assertEquals(new BigDecimal("1234.57"), soma);
    }

    // DEFINIÇÃO DO FINANCEIRO

    @Test
    void deveAplicarDescontoEGerarParcelasMensais() {
        PlanoTratamento plano = novoPlano();

        plano.definirFinanceiro(
            new BigDecimal("1200"), new BigDecimal("200"), 4, LocalDate.of(2026, 12, 10)
        );

        List<ParcelaPagamento> parcelas = parcelasOrdenadas(plano);
        assertEquals(4, parcelas.size());
        assertEquals(new BigDecimal("250.00"), parcelas.get(0).getValor());
        assertEquals(LocalDate.of(2026, 12, 10), parcelas.get(0).getVencimento());
        assertEquals(LocalDate.of(2027, 1, 10), parcelas.get(1).getVencimento());
        assertEquals(LocalDate.of(2027, 3, 10), parcelas.get(3).getVencimento());
        assertEquals(StatusParcela.PENDENTE, parcelas.get(0).getStatus());
        assertEquals(new BigDecimal("200.00"), plano.getDesconto());
    }

    @Test
    void semDescontoDeveAssumirZero() {
        PlanoTratamento plano = novoPlano();

        plano.definirFinanceiro(new BigDecimal("500"), null, 1, HOJE);

        assertEquals(new BigDecimal("0.00"), plano.getDesconto());
        assertEquals(new BigDecimal("500.00"), parcelasOrdenadas(plano).get(0).getValor());
    }

    @Test
    void naoDeveAceitarValorTotalInvalido() {
        PlanoTratamento plano = novoPlano();

        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(null, null, 1, HOJE));
        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(BigDecimal.ZERO, null, 1, HOJE));
        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("-10"), null, 1, HOJE));
    }

    @Test
    void naoDeveAceitarDescontoNegativoOuNaoMenorQueTotal() {
        PlanoTratamento plano = novoPlano();

        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), new BigDecimal("-1"), 1, HOJE));
        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), new BigDecimal("100"), 1, HOJE));
        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), new BigDecimal("150"), 1, HOJE));
    }

    @Test
    void naoDeveAceitarNumeroDeParcelasForaDoLimite() {
        PlanoTratamento plano = novoPlano();

        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), null, 0, HOJE));
        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), null,
                PlanoTratamento.MAX_PARCELAS + 1, HOJE));
    }

    @Test
    void naoDeveAceitarPlanoSemPrimeiroVencimento() {
        PlanoTratamento plano = novoPlano();

        assertThrows(IllegalArgumentException.class,
            () -> plano.definirFinanceiro(new BigDecimal("100"), null, 2, null));
    }

    @Test
    void naoDeveRedefinirFinanceiroAposPagamento() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);
        plano.darBaixaParcela(1L, FormaPagamento.PIX, HOJE, HOJE);

        assertThrows(ConflitoException.class,
            () -> plano.definirFinanceiro(new BigDecimal("400"), null, 2, HOJE));
    }

    @Test
    void podeRedefinirFinanceiroEnquantoNadaFoiPago() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);

        plano.definirFinanceiro(new BigDecimal("400"), null, 2, HOJE);

        assertEquals(2, plano.getParcelas().size());
        assertEquals(new BigDecimal("400.00"), plano.getValorTotal());
    }

    // BAIXA DE PARCELA

    @Test
    void baixaDeveMarcarParcelaComoPagaComFormaEData() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);

        plano.darBaixaParcela(2L, FormaPagamento.CARTAO, LocalDate.of(2026, 11, 20), HOJE);

        ParcelaPagamento paga = parcelasOrdenadas(plano).get(1);
        assertEquals(StatusParcela.PAGO, paga.getStatus());
        assertEquals(FormaPagamento.CARTAO, paga.getFormaPagamento());
        assertEquals(LocalDate.of(2026, 11, 20), paga.getDataBaixa());
    }

    @Test
    void baixaSemFormaDePagamentoDeveSerRecusada() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);

        assertThrows(IllegalArgumentException.class,
            () -> plano.darBaixaParcela(1L, null, HOJE, HOJE));
    }

    @Test
    void baixaDuplicadaDeveSerRecusada() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);
        plano.darBaixaParcela(1L, FormaPagamento.PIX, HOJE, HOJE);

        assertThrows(ConflitoException.class,
            () -> plano.darBaixaParcela(1L, FormaPagamento.PIX, HOJE, HOJE));
    }

    @Test
    void dataDaBaixaNaoPodeSerFutura() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);

        assertThrows(IllegalArgumentException.class,
            () -> plano.darBaixaParcela(1L, FormaPagamento.BOLETO, HOJE.plusDays(1), HOJE));
    }

    @Test
    void parcelaDeOutroPlanoOuInexistenteDeveSerNaoEncontrada() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, HOJE);
        persistir(plano);

        assertThrows(NaoEncontradoException.class,
            () -> plano.darBaixaParcela(999L, FormaPagamento.DINHEIRO, HOJE, HOJE));
    }

    // ATRASO

    @Test
    void pendenteComVencimentoAnteriorAHojeEstaEmAtraso() {
        ParcelaPagamento p = new ParcelaPagamento(
            novoPlano(), 1, new BigDecimal("100"), HOJE.minusDays(1)
        );

        assertTrue(p.isEmAtraso(HOJE));
    }

    @Test
    void vencimentoHojeNaoEstaEmAtraso() {
        ParcelaPagamento p = new ParcelaPagamento(novoPlano(), 1, new BigDecimal("100"), HOJE);

        assertFalse(p.isEmAtraso(HOJE));
    }

    @Test
    void parcelaPagaNuncaEstaEmAtraso() {
        PlanoTratamento plano = novoPlano();
        plano.definirFinanceiro(new BigDecimal("100"), null, 1, HOJE.minusMonths(2));
        persistir(plano);
        plano.darBaixaParcela(1L, FormaPagamento.PIX, HOJE.minusMonths(1), HOJE);

        assertFalse(parcelasOrdenadas(plano).get(0).isEmAtraso(HOJE));
    }

    // FICHA FINANCEIRA (resposta)

    @Test
    void fichaDeveSomarPagoEmAbertoEAtrasado() {
        PlanoTratamento plano = novoPlano();
        // Três parcelas de 100: vencem em 10/10, 10/11 e 10/12.
        plano.definirFinanceiro(new BigDecimal("300"), null, 3, LocalDate.of(2026, 10, 10));
        persistir(plano);
        // A primeira foi paga em 10/11; a segunda continua vencida; a terceira ainda não venceu.
        plano.darBaixaParcela(1L, FormaPagamento.PIX, LocalDate.of(2026, 11, 10), HOJE);

        PlanoTratamentoResponse.FinanceiroResponse f =
            PlanoTratamentoResponse.from(plano, HOJE).financeiro();

        assertEquals(new BigDecimal("300.00"), f.valorFinal());
        assertEquals(3, f.numeroParcelas());
        assertEquals(0, new BigDecimal("100.00").compareTo(f.totalPago()));
        assertEquals(0, new BigDecimal("200.00").compareTo(f.totalEmAberto()));
        assertEquals(0, new BigDecimal("100.00").compareTo(f.totalEmAtraso()));

        assertTrue(f.parcelas().get(1).emAtraso());
        assertFalse(f.parcelas().get(2).emAtraso());
    }

    @Test
    void planoSemFinanceiroDeveTerFichaNula() {
        PlanoTratamentoResponse resposta = PlanoTratamentoResponse.from(novoPlano(), HOJE);

        assertNull(resposta.financeiro());
    }
}
