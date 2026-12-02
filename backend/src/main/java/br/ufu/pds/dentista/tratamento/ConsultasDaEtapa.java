package br.ufu.pds.dentista.tratamento;

/**
 * O que o tratamento precisa saber sobre as consultas.
 * A implementação fica no pacote agendamento, para que o tratamento
 * não dependa dele (inversão de dependência).
 */
public interface ConsultasDaEtapa {

    boolean existeConsultaVinculada(Long etapaId);
}
