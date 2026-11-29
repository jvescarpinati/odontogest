package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.paciente.Paciente;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** US05 - Validação do cálculo percentual de progresso do tratamento. */
class ProgressoTratamentoTest {

    @ParameterizedTest(name = "{0} de {1} etapas = {2}%")
    @CsvSource({
        "0, 0, 0",
        "0, 4, 0",
        "1, 4, 25",
        "2, 4, 50",
        "1, 3, 33",
        "2, 3, 67",
        "1, 6, 17",
        "4, 4, 100"
    })
    void deveCalcularPercentualArredondado(
            int concluidas, int total, int esperado) {

        ProgressoTratamento p = ProgressoTratamento.calcular(
            concluidas, total, StatusPlanoTratamento.ATIVO);

        assertEquals(esperado, p.percentual());
        assertEquals(concluidas, p.etapasConcluidas());
        assertEquals(total, p.totalEtapas());
    }

    @Test
    void deveSugerirConclusaoQuandoTodasEtapasFinalizadas() {
        ProgressoTratamento p = ProgressoTratamento.calcular(
            3, 3, StatusPlanoTratamento.ATIVO);

        assertTrue(p.sugerirConclusao());
    }

    @Test
    void naoDeveSugerirConclusaoComEtapasPendentes() {
        ProgressoTratamento p = ProgressoTratamento.calcular(
            2, 3, StatusPlanoTratamento.ATIVO);

        assertFalse(p.sugerirConclusao());
    }

    @Test
    void naoDeveSugerirConclusaoParaPlanoSemEtapas() {
        ProgressoTratamento p = ProgressoTratamento.calcular(
            0, 0, StatusPlanoTratamento.ATIVO);

        assertFalse(p.sugerirConclusao());
    }

    @Test
    void naoDeveSugerirConclusaoParaPlanoJaConcluido() {
        ProgressoTratamento p = ProgressoTratamento.calcular(
            3, 3, StatusPlanoTratamento.CONCLUIDO);

        assertFalse(p.sugerirConclusao());
        assertEquals(100, p.percentual());
    }

    @Test
    void deveRejeitarQuantidadesInvalidas() {
        assertThrows(IllegalArgumentException.class,
            () -> ProgressoTratamento.calcular(5, 3, StatusPlanoTratamento.ATIVO));
        assertThrows(IllegalArgumentException.class,
            () -> ProgressoTratamento.calcular(-1, 3, StatusPlanoTratamento.ATIVO));
    }

    @Test
    void planoDeveRecalcularProgressoConformeEtapasSaoConcluidas() {
        PlanoTratamento plano =
            new PlanoTratamento("Tratamento", mock(Paciente.class));
        plano.adicionarEtapa("Avaliação");
        plano.adicionarEtapa("Limpeza");
        plano.adicionarEtapa("Restauração");
        plano.adicionarEtapa("Retorno");
        plano.alterarStatus(StatusPlanoTratamento.ATIVO);

        assertEquals(0, plano.calcularProgresso().percentual());

        plano.getEtapas().get(0).concluir(LocalDateTime.now());
        assertEquals(25, plano.calcularProgresso().percentual());

        plano.getEtapas().get(2).concluir(LocalDateTime.now());
        assertEquals(50, plano.calcularProgresso().percentual());
        assertFalse(plano.calcularProgresso().sugerirConclusao());

        plano.getEtapas().get(1).concluir(LocalDateTime.now());
        plano.getEtapas().get(3).concluir(LocalDateTime.now());

        ProgressoTratamento fim = plano.calcularProgresso();
        assertEquals(100, fim.percentual());
        assertTrue(fim.sugerirConclusao());
    }
}
