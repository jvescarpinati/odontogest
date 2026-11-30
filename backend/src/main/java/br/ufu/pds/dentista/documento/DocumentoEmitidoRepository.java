package br.ufu.pds.dentista.documento;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentoEmitidoRepository extends JpaRepository<DocumentoEmitido, Long> {

    /** Histórico de documentos do paciente, do mais recente para o mais antigo. */
    @EntityGraph(attributePaths = {"paciente", "agendamento"})
    List<DocumentoEmitido> findByPacienteIdOrderByEmitidoEmDesc(Long pacienteId);

    /** Busca já trazendo paciente e consulta, que são usados na geração do PDF. */
    @EntityGraph(attributePaths = {"paciente", "agendamento"})
    Optional<DocumentoEmitido> findWithPacienteById(Long id);
}
