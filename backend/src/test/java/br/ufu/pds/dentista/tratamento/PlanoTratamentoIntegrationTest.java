package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** US03, US05 e US06 - Planos de tratamento pela API, com o banco H2. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:planos;MODE=PostgreSQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PlanoTratamentoIntegrationTest {

    private static final String PLANOS = "/api/planos-tratamento";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PacienteRepository pacienteRepository;

    private long pacienteId;
    private long planoId;
    private long etapaA;
    private long etapaB;
    private long etapaC;

    @BeforeEach
    void criarPlanoComTresEtapas() throws Exception {
        pacienteId = pacienteRepository.save(new Paciente(
                "Ana", "11144477735", LocalDate.of(1985, 3, 10),
                "34988887777", null, null)).getId();

        planoId = corpo(enviar(post(PLANOS),
                "{\"titulo\":\"Reabilitação\",\"pacienteId\":" + pacienteId + "}"))
                .get("id").asLong();

        adicionarEtapa("A");
        adicionarEtapa("B");
        JsonNode etapas = adicionarEtapa("C").get("etapas");
        etapaA = etapas.get(0).get("id").asLong();
        etapaB = etapas.get(1).get("id").asLong();
        etapaC = etapas.get(2).get("id").asLong();
    }

    @Test
    void listagemNaoRepeteEtapasQuandoOPlanoTemVariasParcelas() throws Exception {
        enviar(put(PLANOS + "/" + planoId + "/financeiro"),
                "{\"valorTotal\":1000,\"desconto\":0,\"numeroParcelas\":4,"
                + "\"primeiroVencimento\":\"2099-01-10\"}").andExpect(status().isOk());

        mvc.perform(get(PLANOS).param("pacienteId", String.valueOf(pacienteId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].etapas[*].procedimento", contains("A", "B", "C")))
                .andExpect(jsonPath("$[0].progresso.totalEtapas").value(3))
                .andExpect(jsonPath("$[0].financeiro.parcelas", hasSize(4)));
    }

    @Test
    void reordenaERemoveEtapasMantendoASequencia() throws Exception {
        enviar(put(PLANOS + "/" + planoId + "/etapas/ordem"),
                "{\"idsOrdenados\":[" + etapaC + "," + etapaA + "," + etapaB + "]}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etapas[*].procedimento", contains("C", "A", "B")));

        mvc.perform(delete(PLANOS + "/" + planoId + "/etapas/" + etapaA))
                .andExpect(status().isOk());

        mvc.perform(get(PLANOS + "/" + planoId))
                .andExpect(jsonPath("$.etapas[*].procedimento", contains("C", "B")))
                .andExpect(jsonPath("$.etapas[*].ordem", contains(1, 2)));
    }

    @Test
    void naoRemoveEtapaVinculadaAUmaConsulta() throws Exception {
        enviar(post("/api/agendamentos"),
                "{\"pacienteId\":" + pacienteId + ",\"etapaId\":" + etapaA
                + ",\"dataHoraInicio\":\"2099-06-01T10:00:00\""
                + ",\"dataHoraFim\":\"2099-06-01T11:00:00\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.etapaId").value(etapaA));

        mvc.perform(delete(PLANOS + "/" + planoId + "/etapas/" + etapaA))
                .andExpect(status().isConflict());

        mvc.perform(get(PLANOS + "/" + planoId))
                .andExpect(jsonPath("$.etapas", hasSize(3)));
    }

    @Test
    void errosUsamOMesmoFormatoDoRestanteDaApi() throws Exception {
        mvc.perform(get(PLANOS + "/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.mensagem").value("Plano de tratamento não encontrado."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());

        enviar(patch(PLANOS + "/" + planoId + "/status"), "{\"status\":\"ATIVO\"}");
        enviar(post(PLANOS + "/" + planoId + "/etapas"), "{\"procedimento\":\"D\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.mensagem").value("O plano precisa estar em elaboração."));
    }

    private JsonNode adicionarEtapa(String procedimento) throws Exception {
        return corpo(enviar(post(PLANOS + "/" + planoId + "/etapas"),
                "{\"procedimento\":\"" + procedimento + "\"}"));
    }

    private ResultActions enviar(MockHttpServletRequestBuilder req, String corpo) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private JsonNode corpo(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
