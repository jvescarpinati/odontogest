package br.ufu.pds.dentista.evolucao;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** US05 - Linha do tempo (diário clínico) exibida no prontuário do paciente. */
@RestController
@RequestMapping("/api/pacientes/{pacienteId}/evolucoes")
public class EvolucaoClinicaController {

    private final EvolucaoClinicaRepository repository;

    public EvolucaoClinicaController(EvolucaoClinicaRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<EvolucaoClinicaResponse> linhaDoTempo(
            @PathVariable Long pacienteId) {

        return repository
            .findByPlanoPacienteIdOrderByRegistradaEmAscIdAsc(pacienteId)
            .stream()
            .map(EvolucaoClinicaResponse::from)
            .toList();
    }
}
