package br.ufu.pds.dentista.tratamento;

public record PlanoTratamentoRequest(
    String titulo,
    Long pacienteId,
    Boolean ortodontico // US08: opcional; ausente = false
) {}