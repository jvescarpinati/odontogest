package br.ufu.pds.dentista.agendamento;

import br.ufu.pds.dentista.common.ConflitoException;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * US04 - Testes de concorrência e integridade de horários, com transações
 * reais no H2. Cada requisição simultânea usa a própria thread e transação.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us04_integridade;MODE=PostgreSQL;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AgendamentoIntegridadeTest {

    private static final int REQUISICOES = 8;
    private static final LocalDateTime INICIO = LocalDateTime.of(2099, 6, 1, 10, 0);

    @Autowired AgendamentoService service;
    @Autowired AgendamentoRepository agendamentoRepository;
    @Autowired PacienteRepository pacienteRepository;
    @Autowired JdbcTemplate jdbc;

    private Long pacienteId;

    @BeforeEach
    void criarPaciente() {
        pacienteId = pacienteRepository.save(new Paciente(
                "Ana", "11144477735", LocalDate.of(1985, 3, 10),
                "34988887777", null, null)).getId();
    }

    @Test
    void criacoesSimultaneasNoMesmoHorarioGravamApenasUmaConsulta() throws Exception {
        List<Callable<AgendamentoResponse>> tarefas = new ArrayList<>();
        for (int i = 0; i < REQUISICOES; i++) {
            // Horários diferentes, mas todos se sobrepõem.
            LocalDateTime inicio = INICIO.plusMinutes(i);
            tarefas.add(() -> service.criar(req(inicio)));
        }

        assertThat(executarJuntas(tarefas)).isEqualTo(1);
        assertThat(agendamentoRepository.count()).isEqualTo(1);
    }

    @Test
    void remarcacoesSimultaneasParaOMesmoHorarioAceitamApenasUma() throws Exception {
        List<Callable<AgendamentoResponse>> tarefas = new ArrayList<>();
        for (int i = 1; i <= REQUISICOES; i++) {
            Long id = service.criar(req(INICIO.plusDays(i))).id();
            tarefas.add(() -> service.atualizar(id, req(INICIO)));
        }

        assertThat(executarJuntas(tarefas)).isEqualTo(1);
        assertThat(agendamentoRepository.findByIntervalo(INICIO, INICIO.plusHours(1))).hasSize(1);
    }

    @Test
    void consultaCanceladaNaoPodeVoltarAOcuparOHorario() {
        Long cancelada = service.criar(req(INICIO)).id();
        service.cancelar(cancelada);
        service.criar(req(INICIO)); // o horário foi liberado

        assertThatThrownBy(() -> service.confirmar(cancelada)).isInstanceOf(ConflitoException.class);
        assertThatThrownBy(() -> service.realizar(cancelada)).isInstanceOf(ConflitoException.class);
        assertThat(service.buscarPorId(cancelada).status()).isEqualTo("CANCELADA");
    }

    @Test
    void bancoRecusaEtapaInexistente() {
        Long id = service.criar(req(INICIO)).id();

        assertThatThrownBy(() -> jdbc.update(
                "UPDATE agendamento SET etapa_id = 999999 WHERE id = ?", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /** Inicia todas as tarefas juntas e devolve quantas terminaram sem conflito. */
    private static int executarJuntas(List<Callable<AgendamentoResponse>> tarefas) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(tarefas.size());
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Boolean>> resultados = new ArrayList<>();
            for (Callable<AgendamentoResponse> tarefa : tarefas) {
                resultados.add(executor.submit(() -> {
                    largada.await();
                    try {
                        tarefa.call();
                        return true;
                    } catch (ConflitoException e) {
                        return false; // qualquer outro erro faz o teste falhar
                    }
                }));
            }
            largada.countDown();

            int aceitas = 0;
            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(30, TimeUnit.SECONDS)) aceitas++;
            }
            return aceitas;
        } finally {
            executor.shutdownNow();
        }
    }

    private AgendamentoRequest req(LocalDateTime inicio) {
        return new AgendamentoRequest(pacienteId, inicio, inicio.plusHours(1), null, null);
    }
}
