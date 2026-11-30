package br.ufu.pds.dentista.retorno;

import br.ufu.pds.dentista.agendamento.StatusAgendamento;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.tratamento.PlanoTratamento;
import br.ufu.pds.dentista.tratamento.StatusPlanoTratamento;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * US08 - Consultas de leitura do painel de retornos.
 * É só leitura (Repository, não JpaRepository): agrega dados de pacientes,
 * agendamentos, planos e evoluções sem criar uma entidade nova.
 */
public interface RetornoRepository extends Repository<Paciente, Long> {

    /**
     * Pacientes ativos cuja última consulta REALIZADA é anterior ao limite,
     * ou que nunca tiveram consulta realizada.
     *
     * Uma única consulta agregada (LEFT JOIN + GROUP BY + HAVING) em vez de
     * buscar paciente por paciente. O índice idx_agendamento_paciente_status_data
     * (paciente_id, status, data_hora_inicio) atende o JOIN e o MAX.
     * Ordena do contato mais "atrasado" para o mais recente; quem nunca consultou vem primeiro.
     */
    @Query("""
           SELECT new br.ufu.pds.dentista.retorno.UltimaConsulta(
                  p.id, p.nome, p.cpf, p.telefone, MAX(a.dataHoraInicio))
           FROM Paciente p
           LEFT JOIN Agendamento a ON a.paciente = p AND a.status = :realizada
           WHERE p.ativo = true
           GROUP BY p.id, p.nome, p.cpf, p.telefone
           HAVING MAX(a.dataHoraInicio) IS NULL OR MAX(a.dataHoraInicio) < :limite
           ORDER BY MAX(a.dataHoraInicio) ASC NULLS FIRST, p.nome ASC
           """)
    List<UltimaConsulta> pacientesSemConsultaDesde(@Param("limite") LocalDateTime limite,
                                                   @Param("realizada") StatusAgendamento realizada);

    /** Próxima consulta futura ainda ativa (agendada ou confirmada) de cada paciente. */
    @Query("""
           SELECT a.paciente.id, MIN(a.dataHoraInicio)
           FROM Agendamento a
           WHERE a.paciente.id IN :pacienteIds
             AND a.status IN :statusAtivos
             AND a.dataHoraInicio > :agora
           GROUP BY a.paciente.id
           """)
    List<Object[]> proximasConsultas(@Param("pacienteIds") Collection<Long> pacienteIds,
                                     @Param("statusAtivos") Collection<StatusAgendamento> statusAtivos,
                                     @Param("agora") LocalDateTime agora);

    /** Planos ortodônticos ativos de pacientes ativos, já com o paciente carregado. */
    @Query("""
           SELECT pl FROM PlanoTratamento pl
           JOIN FETCH pl.paciente p
           WHERE pl.ortodontico = true
             AND pl.status = :ativo
             AND p.ativo = true
           """)
    List<PlanoTratamento> planosOrtodonticosAtivos(@Param("ativo") StatusPlanoTratamento ativo);

    /** Data da evolução clínica mais recente de cada plano. */
    @Query("""
           SELECT e.plano.id, MAX(e.registradaEm)
           FROM EvolucaoClinica e
           WHERE e.plano.id IN :planoIds
           GROUP BY e.plano.id
           """)
    List<Object[]> ultimaEvolucaoPorPlano(@Param("planoIds") Collection<Long> planoIds);

    /** Data da consulta realizada mais recente vinculada a alguma etapa de cada plano. */
    @Query("""
           SELECT et.plano.id, MAX(a.dataHoraInicio)
           FROM Agendamento a, EtapaTratamento et
           WHERE a.etapaId = et.id
             AND a.status = :realizada
             AND et.plano.id IN :planoIds
           GROUP BY et.plano.id
           """)
    List<Object[]> ultimaConsultaPorPlano(@Param("planoIds") Collection<Long> planoIds,
                                          @Param("realizada") StatusAgendamento realizada);
}
