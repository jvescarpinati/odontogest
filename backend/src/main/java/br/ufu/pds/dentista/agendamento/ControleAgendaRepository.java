package br.ufu.pds.dentista.agendamento;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ControleAgendaRepository extends JpaRepository<ControleAgenda, Long> {

    /** SELECT ... FOR UPDATE: outras transações esperam até esta terminar. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ControleAgenda c WHERE c.id = :id")
    Optional<ControleAgenda> bloquear(@Param("id") Long id);
}
