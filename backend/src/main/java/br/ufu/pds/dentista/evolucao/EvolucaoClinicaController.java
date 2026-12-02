package br.ufu.pds.dentista.evolucao;

import org.springframework.web.bind.annotation.*;

import java.util.List;

/** US05 - Linha do tempo (diário clínico) exibida no prontuário do paciente. */
@RestController
@RequestMapping("/api/pacientes/{pacienteId}/evolucoes")
public class EvolucaoClinicaController {

    private final EvolucaoClinicaService service;

    public EvolucaoClinicaController(EvolucaoClinicaService service) {
        this.service = service;
    }

    @GetMapping
    public List<EvolucaoClinicaResponse> linhaDoTempo(
            @PathVariable Long pacienteId) {

        return service.linhaDoTempo(pacienteId);
    }
}
