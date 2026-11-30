package br.ufu.pds.dentista.retorno;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ContatoRetornoRepository extends JpaRepository<ContatoRetorno, Long> {

    List<ContatoRetorno> findByPacienteIdOrderByRegistradoEmDescIdDesc(Long pacienteId);

    /**
     * Contatos dos pacientes informados, do mais recente para o mais antigo.
     * O serviço fica com o primeiro de cada paciente (o último contato).
     */
    @Query("""
           SELECT c FROM ContatoRetorno c
           WHERE c.paciente.id IN :pacienteIds
           ORDER BY c.registradoEm DESC, c.id DESC
           """)
    List<ContatoRetorno> contatosDosPacientes(@Param("pacienteIds") Collection<Long> pacienteIds);
}
