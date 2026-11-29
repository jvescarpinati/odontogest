package br.ufu.pds.dentista.evolucao;

import java.time.LocalDateTime;

public record EvolucaoClinicaResponse(
    Long id,
    Long planoId,
    String planoTitulo,
    Long etapaId,
    String procedimento,
    String texto,
    LocalDateTime registradaEm
) {
    public static EvolucaoClinicaResponse from(EvolucaoClinica e) {
        return new EvolucaoClinicaResponse(
            e.getId(),
            e.getPlano().getId(),
            e.getPlano().getTitulo(),
            e.getEtapa().getId(),
            e.getEtapa().getProcedimento(),
            e.getTexto(),
            e.getRegistradaEm()
        );
    }
}
