package br.ufu.pds.dentista.evolucao;

import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * US05 - Fluxo completo pela API: concluir etapas com observações,
 * acompanhar o percentual, receber a sugestão de conclusão e consultar a
 * linha do tempo do prontuário.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us05;MODE=PostgreSQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
class EvolucaoClinicaIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PacienteRepository pacienteRepository;

    @Test
    void fluxoCompletoDeProgressoEEvolucaoClinica() throws Exception {
        Paciente paciente = pacienteRepository.save(new Paciente(
                "Ana", "11144477735", LocalDate.of(1985, 3, 10),
                "34988887777", "ana@email.com", "Rua B"));

        long planoId = corpo(enviar(post("/api/planos-tratamento"),
                "{\"titulo\":\"Reabilitação\",\"pacienteId\":" + paciente.getId() + "}"))
                .get("id").asLong();

        enviar(post("/api/planos-tratamento/" + planoId + "/etapas"), "{\"procedimento\":\"Avaliação\"}");
        enviar(post("/api/planos-tratamento/" + planoId + "/etapas"), "{\"procedimento\":\"Restauração\"}");
        JsonNode plano = corpo(enviar(post("/api/planos-tratamento/" + planoId + "/etapas"),
                "{\"procedimento\":\"Retorno\"}"));

        long etapa1 = plano.get("etapas").get(0).get("id").asLong();
        long etapa2 = plano.get("etapas").get(1).get("id").asLong();
        long etapa3 = plano.get("etapas").get(2).get("id").asLong();

        // Plano ainda em elaboração: não permite concluir etapa
        enviar(post(conclusao(planoId, etapa1)), "{}").andExpect(status().isConflict());

        enviar(patch("/api/planos-tratamento/" + planoId + "/status"), "{\"status\":\"ATIVO\"}")
                .andExpect(jsonPath("$.progresso.percentual").value(0));

        enviar(post(conclusao(planoId, etapa1)), "{\"observacoes\":\"Sem cáries novas.\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etapas[0].status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.etapas[0].concluidaEm").isNotEmpty())
                .andExpect(jsonPath("$.progresso.etapasConcluidas").value(1))
                .andExpect(jsonPath("$.progresso.totalEtapas").value(3))
                .andExpect(jsonPath("$.progresso.percentual").value(33))
                .andExpect(jsonPath("$.progresso.sugerirConclusao").value(false));

        // Concluir a mesma etapa de novo é conflito
        enviar(post(conclusao(planoId, etapa1)), "{}").andExpect(status().isConflict());

        // Etapa de outro plano / inexistente
        enviar(post(conclusao(planoId, 999_999)), "{}").andExpect(status().isNotFound());

        enviar(post(conclusao(planoId, etapa2)), "{\"observacoes\":\"Resina no 36.\"}")
                .andExpect(jsonPath("$.progresso.percentual").value(67));

        // Observações são opcionais (corpo vazio)
        mvc.perform(post(conclusao(planoId, etapa3)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.progresso.percentual").value(100))
                .andExpect(jsonPath("$.progresso.sugerirConclusao").value(true))
                .andExpect(jsonPath("$.status").value("ATIVO"));

        // Dentista aceita a sugestão
        enviar(patch("/api/planos-tratamento/" + planoId + "/status"), "{\"status\":\"CONCLUIDO\"}")
                .andExpect(jsonPath("$.progresso.sugerirConclusao").value(false));

        // Linha do tempo do prontuário, em ordem cronológica
        mvc.perform(get("/api/pacientes/" + paciente.getId() + "/evolucoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[*].procedimento", contains("Avaliação", "Restauração", "Retorno")))
                .andExpect(jsonPath("$[0].texto").value("Sem cáries novas."))
                .andExpect(jsonPath("$[1].texto").value("Resina no 36."))
                .andExpect(jsonPath("$[2].texto").value(nullValue()))
                .andExpect(jsonPath("$[0].planoTitulo").value("Reabilitação"))
                .andExpect(jsonPath("$[0].registradaEm").isNotEmpty());
    }

    private static String conclusao(long planoId, long etapaId) {
        return "/api/planos-tratamento/" + planoId + "/etapas/" + etapaId + "/conclusao";
    }

    private ResultActions enviar(
            org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder req,
            String corpo) throws Exception {
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private JsonNode corpo(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }
}
