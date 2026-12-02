package br.ufu.pds.dentista.tratamento;

import java.time.LocalDateTime;

/**
 * O que o tratamento precisa para registrar a evolução clínica.
 * A implementação fica no pacote evolucao, para que o tratamento
 * não dependa dele (inversão de dependência).
 */
public interface RegistroDeEvolucao {

    void registrar(
        PlanoTratamento plano,
        EtapaTratamento etapa,
        String observacoes,
        LocalDateTime registradaEm
    );
}
