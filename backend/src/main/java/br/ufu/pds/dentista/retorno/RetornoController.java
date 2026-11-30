package br.ufu.pds.dentista.retorno;

import br.ufu.pds.dentista.retorno.RetornoDtos.ContatoRequest;
import br.ufu.pds.dentista.retorno.RetornoDtos.ContatoResponse;
import br.ufu.pds.dentista.retorno.RetornoDtos.OrtodonticoResponse;
import br.ufu.pds.dentista.retorno.RetornoDtos.PacienteRetornoResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/** US08 - Painel de lembretes de retorno e controle de contatos. */
@RestController
@RequestMapping("/api/retornos")
public class RetornoController {

    private final RetornoService service;

    public RetornoController(RetornoService service) {
        this.service = service;
    }

    /** GET /api/retornos/pacientes?meses=6&incluirNuncaConsultados=true&ocultarComConsultaMarcada=true */
    @GetMapping("/pacientes")
    public List<PacienteRetornoResponse> pacientes(
            @RequestParam(defaultValue = "" + RetornoService.MESES_PADRAO) int meses,
            @RequestParam(defaultValue = "true") boolean incluirNuncaConsultados,
            @RequestParam(defaultValue = "true") boolean ocultarComConsultaMarcada) {
        return service.pacientesParaRetorno(meses, incluirNuncaConsultados, ocultarComConsultaMarcada,
                LocalDateTime.now());
    }

    /** GET /api/retornos/ortodonticos?dias=30 */
    @GetMapping("/ortodonticos")
    public List<OrtodonticoResponse> ortodonticos(
            @RequestParam(defaultValue = "" + RetornoService.DIAS_MANUTENCAO_PADRAO) int dias) {
        return service.ortodonticosSemManutencao(dias, LocalDateTime.now());
    }

    /** POST /api/retornos/contatos */
    @PostMapping("/contatos")
    @ResponseStatus(HttpStatus.CREATED)
    public ContatoResponse registrarContato(@Valid @RequestBody ContatoRequest req) {
        return service.registrarContato(req, LocalDateTime.now());
    }

    /** GET /api/retornos/contatos/paciente/{pacienteId} */
    @GetMapping("/contatos/paciente/{pacienteId}")
    public List<ContatoResponse> historico(@PathVariable Long pacienteId) {
        return service.historicoContatos(pacienteId);
    }
}
