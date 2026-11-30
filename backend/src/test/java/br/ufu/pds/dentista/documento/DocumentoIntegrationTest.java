package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.agendamento.Agendamento;
import br.ufu.pds.dentista.agendamento.AgendamentoRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** US07 - Fluxo pela API: modelos, prévia, emissão, histórico e download do PDF. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:us07;MODE=PostgreSQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "odontogest.dentista.nome=Dr. Teste",
        "odontogest.dentista.cro=CRO-MG 99999"})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DocumentoIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PacienteRepository pacienteRepository;
    @Autowired AgendamentoRepository agendamentoRepository;

    Paciente maria;
    Paciente joao;
    Agendamento consultaDaMaria;

    @BeforeEach
    void preparar() {
        maria = pacienteRepository.save(new Paciente("Maria Silva", "52998224725",
                LocalDate.of(1990, 5, 20), "34999990000", null, "Rua A, 123"));
        joao = pacienteRepository.save(new Paciente("João Souza", "11144477735",
                LocalDate.of(1985, 3, 10), "34988887777", null, null));
        consultaDaMaria = agendamentoRepository.save(new Agendamento(maria,
                LocalDateTime.of(2026, 11, 28, 14, 0), LocalDateTime.of(2026, 11, 28, 15, 30), null));
    }

    private String emissao(Long pacienteId, String modelo, Long agendamentoId, String texto) throws Exception {
        var corpo = json.createObjectNode()
                .put("pacienteId", pacienteId)
                .put("modelo", modelo)
                .put("texto", texto);
        if (agendamentoId != null) corpo.put("agendamentoId", agendamentoId);
        return json.writeValueAsString(corpo);
    }

    @Test
    void listaOsModelosPreConfigurados() throws Exception {
        mvc.perform(get("/api/documentos/modelos"))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$[*].codigo", containsInAnyOrder(
                   "ATESTADO_COMPARECIMENTO", "RECEITA_SIMPLES",
                   "RECEITA_CONTROLE_ESPECIAL", "ORIENTACOES_POS_OPERATORIAS")))
           .andExpect(jsonPath("$[?(@.codigo=='RECEITA_CONTROLE_ESPECIAL')].vias", contains(2)));
    }

    @Test
    void previaPreencheOModeloComPacienteConsultaEDentista() throws Exception {
        mvc.perform(get("/api/documentos/previa")
                        .param("pacienteId", maria.getId().toString())
                        .param("modelo", "ATESTADO_COMPARECIMENTO")
                        .param("agendamentoId", consultaDaMaria.getId().toString()))
           .andExpect(status().isOk())
           .andExpect(jsonPath("$.texto", containsString("Maria Silva")))
           .andExpect(jsonPath("$.texto", containsString("529.982.247-25")))
           .andExpect(jsonPath("$.texto", containsString("28/11/2026")))
           .andExpect(jsonPath("$.texto", containsString("das 14:00 às 15:30")))
           .andExpect(jsonPath("$.texto", not(containsString("{"))))   // nenhum marcador sobrando
           .andExpect(jsonPath("$.dentistaNome").value("Dr. Teste"))
           .andExpect(jsonPath("$.dentistaCro").value("CRO-MG 99999"));
    }

    @Test
    void emiteDocumentoEDisponibilizaOPdf() throws Exception {
        String resposta = mvc.perform(post("/api/documentos").contentType(MediaType.APPLICATION_JSON)
                        .content(emissao(maria.getId(), "RECEITA_SIMPLES", consultaDaMaria.getId(),
                                "  Amoxicilina 500 mg\nTomar de 8 em 8 horas.  ")))
           .andExpect(status().isCreated())
           .andExpect(header().string("Location", endsWith("/pdf")))
           .andExpect(jsonPath("$.pacienteNome").value("Maria Silva"))
           .andExpect(jsonPath("$.modeloNome").value("Receita simples"))
           .andExpect(jsonPath("$.texto").value("Amoxicilina 500 mg\nTomar de 8 em 8 horas."))
           .andExpect(jsonPath("$.dentistaCro").value("CRO-MG 99999"))
           .andExpect(jsonPath("$.consultaInicio").value("2026-11-28T14:00:00"))
           .andReturn().getResponse().getContentAsString();
        long id = json.readTree(resposta).get("id").asLong();

        byte[] pdf = mvc.perform(get("/api/documentos/" + id + "/pdf"))
           .andExpect(status().isOk())
           .andExpect(content().contentType(MediaType.APPLICATION_PDF))
           .andExpect(header().string("Content-Disposition", containsString("inline")))
           .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");

        mvc.perform(get("/api/documentos/paciente/" + maria.getId()))
           .andExpect(jsonPath("$.length()").value(1))
           .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/api/documentos/paciente/" + joao.getId()))
           .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void naoAceitaConsultaDeOutroPaciente() throws Exception {
        mvc.perform(post("/api/documentos").contentType(MediaType.APPLICATION_JSON)
                        .content(emissao(joao.getId(), "ATESTADO_COMPARECIMENTO", consultaDaMaria.getId(), "Atesto.")))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.mensagem").value("A consulta informada não pertence a este paciente."));
    }

    @Test
    void naoAceitaConsultaCancelada() throws Exception {
        consultaDaMaria.cancelar();
        agendamentoRepository.save(consultaDaMaria);

        mvc.perform(post("/api/documentos").contentType(MediaType.APPLICATION_JSON)
                        .content(emissao(maria.getId(), "ATESTADO_COMPARECIMENTO", consultaDaMaria.getId(), "Atesto.")))
           .andExpect(status().isBadRequest());
    }

    @Test
    void validaCamposObrigatorios() throws Exception {
        mvc.perform(post("/api/documentos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pacienteId\":" + maria.getId() + ",\"texto\":\"   \"}"))
           .andExpect(status().isBadRequest())
           .andExpect(jsonPath("$.campos.modelo").value("Selecione o modelo do documento"))
           .andExpect(jsonPath("$.campos.texto").value("O texto do documento não pode ficar em branco"));
    }

    @Test
    void pacienteOuDocumentoInexistenteRetorna404() throws Exception {
        mvc.perform(post("/api/documentos").contentType(MediaType.APPLICATION_JSON)
                        .content(emissao(999_999L, "RECEITA_SIMPLES", null, "x")))
           .andExpect(status().isNotFound());
        mvc.perform(get("/api/documentos/999999/pdf")).andExpect(status().isNotFound());
    }
}
