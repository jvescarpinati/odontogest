package br.ufu.pds.dentista.documento;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** US07 - DTOs de entrada e saída dos documentos. */
public final class DocumentoDtos {

    private DocumentoDtos() { }

    /** Dados para emitir um documento. O texto é o já revisado pelo dentista. */
    public record EmissaoRequest(
            @NotNull(message = "Paciente é obrigatório")
            Long pacienteId,

            @NotNull(message = "Selecione o modelo do documento")
            ModeloDocumento modelo,

            Long agendamentoId,

            @NotBlank(message = "O texto do documento não pode ficar em branco")
            @Size(max = DocumentoEmitido.TAMANHO_MAXIMO_TEXTO,
                  message = "O texto deve ter no máximo 5000 caracteres")
            String texto
    ) { }

    /** Modelo disponível para seleção na tela. */
    public record ModeloResponse(String codigo, String nome, int vias, String textoPadrao) {
        static ModeloResponse de(ModeloDocumento m) {
            return new ModeloResponse(m.name(), m.getNome(), m.getVias(), m.getTextoPadrao());
        }
    }

    /** Texto do modelo já preenchido com os dados do paciente e da consulta. */
    public record PreviaResponse(String modelo, String texto, String dentistaNome, String dentistaCro) { }

    public record DocumentoResponse(
            Long id,
            Long pacienteId,
            String pacienteNome,
            Long agendamentoId,
            LocalDateTime consultaInicio,
            String modelo,
            String modeloNome,
            String texto,
            String dentistaNome,
            String dentistaCro,
            LocalDateTime emitidoEm
    ) {
        static DocumentoResponse de(DocumentoEmitido d) {
            var consulta = d.getAgendamento();
            return new DocumentoResponse(
                    d.getId(),
                    d.getPaciente().getId(),
                    d.getPaciente().getNome(),
                    consulta != null ? consulta.getId() : null,
                    consulta != null ? consulta.getDataHoraInicio() : null,
                    d.getModelo().name(),
                    d.getModelo().getNome(),
                    d.getTexto(),
                    d.getDentistaNome(),
                    d.getDentistaCro(),
                    d.getEmitidoEm());
        }
    }
}
