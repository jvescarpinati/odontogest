package br.ufu.pds.dentista.evolucao;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvolucaoClinicaRepository
        extends JpaRepository<EvolucaoClinica, Long> {

    /** Todas as evoluções do paciente, em ordem cronológica. */
    @EntityGraph(attributePaths = {"plano", "etapa"})
    List<EvolucaoClinica> findByPlanoPacienteIdOrderByRegistradaEmAscIdAsc(
        Long pacienteId);
}
