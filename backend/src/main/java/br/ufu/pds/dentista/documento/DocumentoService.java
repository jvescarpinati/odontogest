package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.agendamento.Agendamento;
import br.ufu.pds.dentista.agendamento.AgendamentoRepository;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.documento.DocumentoDtos.DocumentoResponse;
import br.ufu.pds.dentista.documento.DocumentoDtos.EmissaoRequest;
import br.ufu.pds.dentista.documento.DocumentoDtos.ModeloResponse;
import br.ufu.pds.dentista.documento.DocumentoDtos.PreviaResponse;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

@Service
public class DocumentoService {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final DocumentoEmitidoRepository documentoRepository;
    private final PacienteRepository pacienteRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final DadosConsultorio consultorio;
    private final GeradorPdf geradorPdf;

    public DocumentoService(DocumentoEmitidoRepository documentoRepository,
                            PacienteRepository pacienteRepository,
                            AgendamentoRepository agendamentoRepository,
                            DadosConsultorio consultorio,
                            GeradorPdf geradorPdf) {
        this.documentoRepository = documentoRepository;
        this.pacienteRepository = pacienteRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.consultorio = consultorio;
        this.geradorPdf = geradorPdf;
    }

    public List<ModeloResponse> modelos() {
        return Arrays.stream(ModeloDocumento.values()).map(ModeloResponse::de).toList();
    }

    /** Texto do modelo preenchido com os dados do paciente e, se informada, da consulta. */
    @Transactional(readOnly = true)
    public PreviaResponse previa(Long pacienteId, ModeloDocumento modelo, Long agendamentoId) {
        Paciente paciente = buscarPaciente(pacienteId);
        Agendamento consulta = buscarConsultaDoPaciente(agendamentoId, pacienteId);
        String texto = preencher(modelo.getTextoPadrao(), paciente, consulta, LocalDate.now());
        return new PreviaResponse(modelo.name(), texto, consultorio.getDentistaNome(), consultorio.getDentistaCro());
    }

    @Transactional
    public DocumentoResponse emitir(EmissaoRequest req) {
        Paciente paciente = buscarPaciente(req.pacienteId());
        Agendamento consulta = buscarConsultaDoPaciente(req.agendamentoId(), req.pacienteId());

        DocumentoEmitido doc = new DocumentoEmitido(
                paciente, consulta, req.modelo(), req.texto().strip(),
                consultorio.getDentistaNome(), consultorio.getDentistaCro(),
                LocalDateTime.now());
        return DocumentoResponse.de(documentoRepository.save(doc));
    }

    @Transactional(readOnly = true)
    public List<DocumentoResponse> listarPorPaciente(Long pacienteId) {
        buscarPaciente(pacienteId);
        return documentoRepository.findByPacienteIdOrderByEmitidoEmDesc(pacienteId)
                .stream().map(DocumentoResponse::de).toList();
    }

    @Transactional(readOnly = true)
    public DocumentoEmitido buscar(Long id) {
        return documentoRepository.findWithPacienteById(id)
                .orElseThrow(() -> new NaoEncontradoException("Documento não encontrado"));
    }

    /** PDF gerado na hora a partir do registro salvo (o banco guarda só os dados). */
    @Transactional(readOnly = true)
    public byte[] gerarPdf(Long id) {
        return geradorPdf.gerar(buscar(id));
    }

    // ---------- regras ----------

    /** Substitui os marcadores do modelo. Sem consulta, usa a data de hoje e deixa os horários em branco. */
    static String preencher(String modelo, Paciente paciente, Agendamento consulta, LocalDate hoje) {
        String data = consulta != null ? consulta.getDataHoraInicio().format(DATA) : hoje.format(DATA);
        String inicio = consulta != null ? consulta.getDataHoraInicio().format(HORA) : "__:__";
        String fim = consulta != null ? consulta.getDataHoraFim().format(HORA) : "__:__";
        return modelo
                .replace("{paciente}", paciente.getNome())
                .replace("{cpf}", GeradorPdf.formatarCpf(paciente.getCpf()))
                .replace("{data}", data)
                .replace("{horaInicio}", inicio)
                .replace("{horaFim}", fim);
    }

    private Paciente buscarPaciente(Long pacienteId) {
        return pacienteRepository.findByIdAndAtivoTrue(pacienteId)
                .orElseThrow(() -> new NaoEncontradoException("Paciente não encontrado"));
    }

    /** A consulta é opcional; se informada, precisa existir, ser do mesmo paciente e não estar cancelada. */
    private Agendamento buscarConsultaDoPaciente(Long agendamentoId, Long pacienteId) {
        if (agendamentoId == null) return null;
        Agendamento consulta = agendamentoRepository.findById(agendamentoId)
                .orElseThrow(() -> new NaoEncontradoException("Consulta não encontrada"));
        if (!consulta.getPaciente().getId().equals(pacienteId)) {
            throw new IllegalArgumentException("A consulta informada não pertence a este paciente.");
        }
        if (consulta.isCancelado()) {
            throw new IllegalArgumentException("Não é possível emitir documento para uma consulta cancelada.");
        }
        return consulta;
    }
}
