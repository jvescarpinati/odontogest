package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.documento.DocumentoDtos.DocumentoResponse;
import br.ufu.pds.dentista.documento.DocumentoDtos.EmissaoRequest;
import br.ufu.pds.dentista.documento.DocumentoDtos.ModeloResponse;
import br.ufu.pds.dentista.documento.DocumentoDtos.PreviaResponse;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** US07 - Emissão de receitas, atestados e orientações em PDF. */
@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoService service;

    public DocumentoController(DocumentoService service) {
        this.service = service;
    }

    /** GET /api/documentos/modelos */
    @GetMapping("/modelos")
    public List<ModeloResponse> modelos() {
        return service.modelos();
    }

    /** GET /api/documentos/previa?pacienteId=1&modelo=ATESTADO_COMPARECIMENTO&agendamentoId=3 */
    @GetMapping("/previa")
    public PreviaResponse previa(@RequestParam Long pacienteId,
                                 @RequestParam ModeloDocumento modelo,
                                 @RequestParam(required = false) Long agendamentoId) {
        return service.previa(pacienteId, modelo, agendamentoId);
    }

    /** POST /api/documentos */
    @PostMapping
    public ResponseEntity<DocumentoResponse> emitir(@Valid @RequestBody EmissaoRequest req) {
        DocumentoResponse criado = service.emitir(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}/pdf").buildAndExpand(criado.id()).toUri();
        return ResponseEntity.created(location).body(criado);
    }

    /** GET /api/documentos/paciente/{pacienteId} */
    @GetMapping("/paciente/{pacienteId}")
    public List<DocumentoResponse> listarPorPaciente(@PathVariable Long pacienteId) {
        return service.listarPorPaciente(pacienteId);
    }

    /** GET /api/documentos/{id}/pdf: abre no navegador, pronto para imprimir ou salvar. */
    @GetMapping("/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) {
        DocumentoEmitido doc = service.buscar(id);
        byte[] conteudo = service.gerarPdf(id);
        String arquivo = doc.getModelo().name().toLowerCase() + "-" + doc.getId() + ".pdf";
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(arquivo, StandardCharsets.UTF_8).build().toString())
                .body(conteudo);
    }
}
