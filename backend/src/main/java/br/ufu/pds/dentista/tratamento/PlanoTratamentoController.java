package br.ufu.pds.dentista.tratamento;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/planos-tratamento")
public class PlanoTratamentoController {

    private final PlanoTratamentoService service;

    public PlanoTratamentoController(PlanoTratamentoService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlanoTratamentoResponse criar(
            @RequestBody PlanoTratamentoRequest request) {

        return PlanoTratamentoResponse.from(
            service.criar(request.titulo(), request.pacienteId(),
                    Boolean.TRUE.equals(request.ortodontico()))
        );
    }

    @GetMapping("/{id}")
    public PlanoTratamentoResponse buscar(@PathVariable Long id) {
        return PlanoTratamentoResponse.from(service.buscar(id));
    }

    @GetMapping
    public List<PlanoTratamentoResponse> listar(
            @RequestParam Long pacienteId) {

        return service.listarPorPaciente(pacienteId).stream()
            .map(PlanoTratamentoResponse::from)
            .toList();
    }

    public record EtapaRequest(String procedimento) {}

    @PostMapping("/{id}/etapas")
    @ResponseStatus(HttpStatus.CREATED)
    public PlanoTratamentoResponse adicionarEtapa(
            @PathVariable Long id,
            @RequestBody EtapaRequest request) {

        return PlanoTratamentoResponse.from(
            service.adicionarEtapa(id, request.procedimento())
        );
    }

    public record StatusRequest(StatusPlanoTratamento status) {}

    @PatchMapping("/{id}/status")
    public PlanoTratamentoResponse alterarStatus(
            @PathVariable Long id,
            @RequestBody StatusRequest request) {

        return PlanoTratamentoResponse.from(
            service.alterarStatus(id, request.status())
        );
    }

    public record ReordenarRequest(List<Long> idsOrdenados) {}

    @PutMapping("/{id}/etapas/ordem")
    public PlanoTratamentoResponse reordenar(
            @PathVariable Long id,
            @RequestBody ReordenarRequest request) {

        return PlanoTratamentoResponse.from(
            service.reordenarEtapas(id, request.idsOrdenados())
        );
    }

    public record ConclusaoEtapaRequest(String observacoes) {}

    /** US05: conclui a etapa e registra a evolução clínica do atendimento. */
    @PostMapping("/{id}/etapas/{etapaId}/conclusao")
    public PlanoTratamentoResponse concluirEtapa(
            @PathVariable Long id,
            @PathVariable Long etapaId,
            @RequestBody(required = false) ConclusaoEtapaRequest request) {

        String observacoes = request == null ? null : request.observacoes();

        return PlanoTratamentoResponse.from(
            service.concluirEtapa(id, etapaId, observacoes)
        );
    }

    @DeleteMapping("/{id}/etapas/{etapaId}")
    public PlanoTratamentoResponse removerEtapa(
            @PathVariable Long id,
            @PathVariable Long etapaId) {

        return PlanoTratamentoResponse.from(
            service.removerEtapa(id, etapaId)
        );
    }

    public record FinanceiroRequest(
        BigDecimal valorTotal,
        BigDecimal desconto,
        Integer numeroParcelas,
        LocalDate primeiroVencimento
    ) {}

    /** US06: define valor total, desconto e número de parcelas do plano. */
    @PutMapping("/{id}/financeiro")
    public PlanoTratamentoResponse definirFinanceiro(
            @PathVariable Long id,
            @RequestBody FinanceiroRequest request) {

        return PlanoTratamentoResponse.from(
            service.definirFinanceiro(
                id,
                request.valorTotal(),
                request.desconto(),
                request.numeroParcelas(),
                request.primeiroVencimento()
            )
        );
    }

    public record BaixaRequest(
        FormaPagamento formaPagamento,
        LocalDate dataPagamento
    ) {}

    /** US06: dá baixa (pago) em uma parcela, registrando a forma de pagamento. */
    @PostMapping("/{id}/parcelas/{parcelaId}/baixa")
    public PlanoTratamentoResponse darBaixa(
            @PathVariable Long id,
            @PathVariable Long parcelaId,
            @RequestBody BaixaRequest request) {

        return PlanoTratamentoResponse.from(
            service.darBaixaParcela(
                id, parcelaId, request.formaPagamento(), request.dataPagamento()
            )
        );
    }
}
