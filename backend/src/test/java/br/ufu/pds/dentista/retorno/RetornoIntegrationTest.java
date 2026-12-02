package br.ufu.pds.dentista.retorno;

import br.ufu.pds.dentista.agendamento.Agendamento;
import br.ufu.pds.dentista.agendamento.AgendamentoRepository;
import br.ufu.pds.dentista.evolucao.EvolucaoClinica;
import br.ufu.pds.dentista.evolucao.EvolucaoClinicaRepository;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import br.ufu.pds.dentista.retorno.RetornoDtos.OrtodonticoResponse;
import br.ufu.pds.dentista.retorno.RetornoDtos.PacienteRetornoResponse;
import br.ufu.pds.dentista.tratamento.EtapaTratamento;
import br.ufu.pds.dentista.tratamento.EtapaTratamentoRepository;
import br.ufu.pds.dentista.tratamento.PlanoTratamento;
import br.ufu.pds.dentista.tratamento.PlanoTratamentoRepository;
import br.ufu.pds.dentista.tratamento.StatusPlanoTratamento;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US08 - Testes funcionais dos filtros de recorrência e datas de retorno.
 * Usam o banco H2 de verdade, então exercitam as consultas agregadas do repositório.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us08;MODE=PostgreSQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class RetornoIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired RetornoService service;
    @Autowired PacienteRepository pacienteRepository;
    @Autowired AgendamentoRepository agendamentoRepository;
    @Autowired PlanoTratamentoRepository planoRepository;
    @Autowired EtapaTratamentoRepository etapaRepository;
    @Autowired EvolucaoClinicaRepository evolucaoRepository;

    private final LocalDateTime agora = LocalDateTime.now().withNano(0);
    private int sequencialCpf = 0;

    // ---------- montagem do cenário ----------

    private Paciente paciente(String nome) {
        String cpf = String.format("%011d", ++sequencialCpf);
        return pacienteRepository.save(new Paciente(nome, cpf, LocalDate.of(1990, 1, 1),
                "3499999000" + sequencialCpf, null, null));
    }

    private Agendamento consulta(Paciente p, LocalDateTime inicio, String status, Long etapaId) {
        Agendamento a = new Agendamento(p, inicio, inicio.plusHours(1), null);
        if (etapaId != null) a.setEtapa(etapaRepository.findById(etapaId).orElseThrow());
        switch (status) {
            case "REALIZADA" -> a.realizar();
            case "CANCELADA" -> a.cancelar();
            case "CONFIRMADA" -> a.confirmar();
            default -> { } // AGENDADA
        }
        return agendamentoRepository.save(a);
    }

    private PlanoTratamento plano(Paciente p, String titulo, boolean ortodontico, boolean ativar) {
        PlanoTratamento pl = new PlanoTratamento(titulo, p, ortodontico);
        pl.adicionarEtapa("Manutenção mensal");
        if (ativar) pl.alterarStatus(StatusPlanoTratamento.ATIVO);
        return planoRepository.save(pl);
    }

    private static List<String> nomes(List<PacienteRetornoResponse> lista) {
        return lista.stream().map(PacienteRetornoResponse::nome).toList();
    }

    // ---------- filtro por tempo desde a última consulta ----------

    @Test
    void filtraPacientesPelaUltimaConsultaRealizada() {
        Paciente oitoMeses = paciente("Ana (8 meses)");
        consulta(oitoMeses, agora.minusMonths(8), "REALIZADA", null);
        consulta(oitoMeses, agora.minusMonths(1), "CANCELADA", null); // cancelada não conta

        Paciente doisMeses = paciente("Bruno (2 meses)");
        consulta(doisMeses, agora.minusMonths(12), "REALIZADA", null);
        consulta(doisMeses, agora.minusMonths(2), "REALIZADA", null); // vale a mais recente

        Paciente nunca = paciente("Carla (nunca)");

        Paciente dezMeses = paciente("Diego (10 meses)");
        consulta(dezMeses, agora.minusMonths(10), "REALIZADA", null);

        Paciente inativo = paciente("Eva (inativa)");
        consulta(inativo, agora.minusMonths(12), "REALIZADA", null);
        inativo.desativar();
        pacienteRepository.save(inativo);

        List<PacienteRetornoResponse> seisMeses = service.pacientesParaRetorno(6, true, true, agora);

        // Quem nunca consultou vem primeiro; depois do mais antigo para o mais recente
        assertThat(nomes(seisMeses)).containsExactly("Carla (nunca)", "Diego (10 meses)", "Ana (8 meses)");
        PacienteRetornoResponse ana = seisMeses.get(2);
        assertThat(ana.ultimaConsulta()).isEqualTo(agora.minusMonths(8));
        assertThat(ana.mesesSemConsulta()).isEqualTo(8);
        assertThat(seisMeses.get(0).ultimaConsulta()).isNull();
        assertThat(seisMeses.get(0).mesesSemConsulta()).isNull();

        // Sem quem nunca consultou
        assertThat(nomes(service.pacientesParaRetorno(6, false, true, agora)))
                .containsExactly("Diego (10 meses)", "Ana (8 meses)");

        // Período maior: 9 meses
        assertThat(nomes(service.pacientesParaRetorno(9, false, true, agora)))
                .containsExactly("Diego (10 meses)");

        // Período menor: 1 mês inclui também o Bruno
        assertThat(nomes(service.pacientesParaRetorno(1, false, true, agora)))
                .containsExactly("Diego (10 meses)", "Ana (8 meses)", "Bruno (2 meses)");
    }

    @Test
    void ocultaQuemJaTemConsultaMarcada() {
        Paciente semRetorno = paciente("Fábio");
        consulta(semRetorno, agora.minusMonths(7), "REALIZADA", null);

        Paciente comRetorno = paciente("Gabi");
        consulta(comRetorno, agora.minusMonths(7), "REALIZADA", null);
        consulta(comRetorno, agora.plusDays(10), "CONFIRMADA", null);
        consulta(comRetorno, agora.plusDays(3), "CANCELADA", null); // cancelada não é "marcada"

        assertThat(nomes(service.pacientesParaRetorno(6, false, true, agora))).containsExactly("Fábio");

        List<PacienteRetornoResponse> todos = service.pacientesParaRetorno(6, false, false, agora);
        assertThat(nomes(todos)).containsExactlyInAnyOrder("Fábio", "Gabi");
        PacienteRetornoResponse gabi = todos.stream().filter(p -> p.nome().equals("Gabi")).findFirst().orElseThrow();
        assertThat(gabi.proximaConsulta()).isEqualTo(agora.plusDays(10));
    }

    @Test
    void rejeitaPeriodoInvalido() {
        assertThatThrownBy(() -> service.pacientesParaRetorno(0, true, true, agora))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.ortodonticosSemManutencao(0, agora))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---------- ortodontia sem manutenção ----------

    @Test
    void destacaOrtodonticosSemManutencaoHaMaisDe30Dias() {
        // Os planos são criados "agora"; avaliamos 40 dias no futuro.
        LocalDateTime daqui40Dias = agora.plusDays(40);

        Paciente p1 = paciente("Helena");
        plano(p1, "Aparelho fixo (sem manutenção)", true, true);

        Paciente p2 = paciente("Igor");
        PlanoTratamento comEvolucao = plano(p2, "Aparelho (com evolução recente)", true, true);
        EtapaTratamento etapaP2 = comEvolucao.getEtapas().get(0);
        evolucaoRepository.save(new EvolucaoClinica(comEvolucao, etapaP2, "Troca de borrachinhas", agora.plusDays(20)));

        Paciente p3 = paciente("Júlia");
        PlanoTratamento comConsulta = plano(p3, "Aparelho (consulta há 35 dias)", true, true);
        consulta(p3, agora.plusDays(5), "REALIZADA", comConsulta.getEtapas().get(0).getId());

        Paciente p4 = paciente("Kleber");
        plano(p4, "Canal (não ortodôntico)", false, true);

        Paciente p5 = paciente("Lara");
        plano(p5, "Aparelho (em elaboração)", true, false);

        List<OrtodonticoResponse> atrasados = service.ortodonticosSemManutencao(30, daqui40Dias);

        assertThat(atrasados).extracting(OrtodonticoResponse::pacienteNome).containsExactly("Helena", "Júlia");
        assertThat(atrasados.get(0).ultimaManutencao()).isNull();
        assertThat(atrasados.get(0).diasSemManutencao()).isEqualTo(40);
        assertThat(atrasados.get(1).ultimaManutencao()).isEqualTo(agora.plusDays(5));
        assertThat(atrasados.get(1).diasSemManutencao()).isEqualTo(35);

        // Hoje ninguém está atrasado (planos recém-criados)
        assertThat(service.ortodonticosSemManutencao(30, agora)).isEmpty();
    }

    // ---------- contatos ----------

    @Test
    void registraContatosEMostraOUltimoNoPainel() throws Exception {
        Paciente p = paciente("Marcos");
        consulta(p, agora.minusMonths(9), "REALIZADA", null);

        mvc.perform(post("/api/retornos/contatos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":" + p.getId() + ",\"status\":\"NAO_ATENDEU\"}"))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.status").value("NAO_ATENDEU"));

        mvc.perform(post("/api/retornos/contatos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":" + p.getId() + ",\"status\":\"AGENDADO\",\"observacao\":\" Retorno dia 10 \"}"))
           .andExpect(status().isCreated())
           .andExpect(jsonPath("$.observacao").value("Retorno dia 10"));

        mvc.perform(get("/api/retornos/pacientes").param("meses", "6"))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[0].nome").value("Marcos"))
           .andExpect(jsonPath("$[0].mesesSemConsulta").value(9))
           .andExpect(jsonPath("$[0].ultimoContato.status").value("AGENDADO"));

        mvc.perform(get("/api/retornos/contatos/paciente/" + p.getId()))
           .andExpect(jsonPath("$.length()").value(2))
           .andExpect(jsonPath("$[0].status").value("AGENDADO"))
           .andExpect(jsonPath("$[1].status").value("NAO_ATENDEU"));
    }

    @Test
    void validaORegistroDeContato() throws Exception {
        Paciente p = paciente("Nina");

        mvc.perform(post("/api/retornos/contatos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":" + p.getId() + "}"))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.campos.status").value("Informe o resultado do contato"));

        mvc.perform(post("/api/retornos/contatos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":999999,\"status\":\"CONTATADO\"}"))
           .andExpect(status().isNotFound());

        mvc.perform(get("/api/retornos/pacientes").param("meses", "0"))
           .andExpect(status().isBadRequest());
    }
}
