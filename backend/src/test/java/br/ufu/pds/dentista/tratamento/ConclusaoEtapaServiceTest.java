package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.common.ConflitoException;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.evolucao.EvolucaoClinica;
import br.ufu.pds.dentista.evolucao.EvolucaoClinicaRepository;
import br.ufu.pds.dentista.evolucao.EvolucaoClinicaService;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** US05 - Conclusão de etapas e registro das notas de evolução clínica. */
@ExtendWith(MockitoExtension.class)
class ConclusaoEtapaServiceTest {

    @Mock PlanoTratamentoRepository planoRepository;
    @Mock PacienteRepository pacienteRepository;
    @Mock ConsultasDaEtapa consultasDaEtapa;
    @Mock EvolucaoClinicaRepository evolucaoRepository;

    private PlanoTratamentoService service;
    private PlanoTratamento plano;

    @BeforeEach
    void preparar() {
        // O serviço de evolução é o real: só os repositórios são simulados.
        service = new PlanoTratamentoService(
            planoRepository, pacienteRepository, consultasDaEtapa,
            new EvolucaoClinicaService(evolucaoRepository));

        plano = new PlanoTratamento("Tratamento", mock(Paciente.class));
        plano.adicionarEtapa("Avaliação inicial");
        plano.adicionarEtapa("Restauração");
        ReflectionTestUtils.setField(plano.getEtapas().get(0), "id", 10L);
        ReflectionTestUtils.setField(plano.getEtapas().get(1), "id", 20L);
        plano.alterarStatus(StatusPlanoTratamento.ATIVO);

        lenient().when(planoRepository.findById(1L)).thenReturn(Optional.of(plano));
        lenient().when(planoRepository.save(plano)).thenReturn(plano);
    }

    @Test
    void deveConcluirEtapaERegistrarEvolucaoComObservacoes() {
        service.concluirEtapa(1L, 10L, "  Paciente sem dor. Retorno em 7 dias.  ");

        EtapaTratamento etapa = plano.getEtapas().get(0);
        assertEquals(StatusEtapa.CONCLUIDA, etapa.getStatus());
        assertNotNull(etapa.getConcluidaEm());

        ArgumentCaptor<EvolucaoClinica> captor = ArgumentCaptor.forClass(EvolucaoClinica.class);
        verify(evolucaoRepository).save(captor.capture());
        EvolucaoClinica evolucao = captor.getValue();
        assertEquals("Paciente sem dor. Retorno em 7 dias.", evolucao.getTexto());
        assertSame(etapa, evolucao.getEtapa());
        assertSame(plano, evolucao.getPlano());
        assertEquals(etapa.getConcluidaEm(), evolucao.getRegistradaEm());

        assertEquals(50, plano.calcularProgresso().percentual());
        verify(planoRepository).save(plano);
    }

    @Test
    void observacoesSaoOpcionais() {
        service.concluirEtapa(1L, 10L, "   ");

        ArgumentCaptor<EvolucaoClinica> captor = ArgumentCaptor.forClass(EvolucaoClinica.class);
        verify(evolucaoRepository).save(captor.capture());
        assertNull(captor.getValue().getTexto());
    }

    @Test
    void deveSugerirConclusaoDoPlanoAposUltimaEtapa() {
        service.concluirEtapa(1L, 10L, "Primeira");
        PlanoTratamento resultado = service.concluirEtapa(1L, 20L, "Última");

        assertEquals(100, resultado.calcularProgresso().percentual());
        assertTrue(resultado.calcularProgresso().sugerirConclusao());
        // a sugestão não conclui o plano sozinha: o dentista confirma
        assertEquals(StatusPlanoTratamento.ATIVO, resultado.getStatus());
    }

    @Test
    void naoDeveConcluirEtapaDuasVezes() {
        service.concluirEtapa(1L, 10L, null);

        assertThrows(ConflitoException.class,
            () -> service.concluirEtapa(1L, 10L, null));

        verify(evolucaoRepository, times(1)).save(any());
    }

    @Test
    void naoDeveConcluirEtapaDePlanoEmElaboracao() {
        plano.alterarStatus(StatusPlanoTratamento.EM_ELABORACAO);

        assertThrows(ConflitoException.class,
            () -> service.concluirEtapa(1L, 10L, null));

        verifyNoInteractions(evolucaoRepository);
    }

    @Test
    void naoDeveConcluirEtapaInexistente() {
        assertThrows(NaoEncontradoException.class,
            () -> service.concluirEtapa(1L, 99L, null));

        verifyNoInteractions(evolucaoRepository);
    }

    @Test
    void naoDeveAceitarObservacoesMuitoLongas() {
        String longo = "a".repeat(EvolucaoClinica.TAMANHO_MAXIMO_TEXTO + 1);

        assertThrows(IllegalArgumentException.class,
            () -> service.concluirEtapa(1L, 10L, longo));

        assertFalse(plano.getEtapas().get(0).isConcluida());
        verifyNoInteractions(evolucaoRepository);
    }

    @Test
    void naoDeveRemoverEtapaConcluida() {
        plano.getEtapas().get(0).concluir(LocalDateTime.now());
        plano.alterarStatus(StatusPlanoTratamento.EM_ELABORACAO);

        assertThrows(ConflitoException.class,
            () -> service.removerEtapa(1L, 10L));

        assertEquals(2, plano.getEtapas().size());
        verify(planoRepository, never()).save(any());
    }
}
