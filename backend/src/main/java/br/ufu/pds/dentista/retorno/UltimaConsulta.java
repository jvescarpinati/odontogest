package br.ufu.pds.dentista.retorno;

import java.time.LocalDateTime;

/**
 * US08 - Projeção da consulta de retorno: um paciente e a data da sua última
 * consulta REALIZADA (null se nunca teve nenhuma).
 */
public record UltimaConsulta(
        Long pacienteId,
        String nome,
        String cpf,
        String telefone,
        LocalDateTime ultimaConsulta
) { }
