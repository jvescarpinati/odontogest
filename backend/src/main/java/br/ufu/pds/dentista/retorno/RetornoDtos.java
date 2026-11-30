package br.ufu.pds.dentista.retorno;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;

/** US08 - DTOs do painel de retornos. */
public final class RetornoDtos {

    private RetornoDtos() { }

    public record ContatoRequest(
            @NotNull(message = "Paciente é obrigatório")
            Long pacienteId,

            @NotNull(message = "Informe o resultado do contato")
            StatusContato status,

            @Size(max = ContatoRetorno.TAMANHO_MAXIMO_OBSERVACAO,
                  message = "A observação deve ter no máximo 500 caracteres")
            String observacao
    ) { }

    public record ContatoResponse(
            Long id,
            Long pacienteId,
            String status,
            String observacao,
            LocalDateTime registradoEm
    ) {
        static ContatoResponse de(ContatoRetorno c) {
            return new ContatoResponse(c.getId(), c.getPaciente().getId(), c.getStatus().name(),
                    c.getObservacao(), c.getRegistradoEm());
        }
    }

    /** Paciente que precisa de retorno. ultimaConsulta/mesesSemConsulta são null se nunca consultou. */
    public record PacienteRetornoResponse(
            Long pacienteId,
            String nome,
            String cpf,
            String telefone,
            LocalDateTime ultimaConsulta,
            Long mesesSemConsulta,
            LocalDateTime proximaConsulta,
            ContatoResponse ultimoContato
    ) { }

    /** Tratamento ortodôntico ativo sem manutenção no período. */
    public record OrtodonticoResponse(
            Long planoId,
            String titulo,
            Long pacienteId,
            String pacienteNome,
            String telefone,
            LocalDateTime ultimaManutencao, // null = nenhuma manutenção desde o início do plano
            LocalDateTime inicioPlano,
            long diasSemManutencao,
            LocalDateTime proximaConsulta,
            ContatoResponse ultimoContato
    ) { }
}
