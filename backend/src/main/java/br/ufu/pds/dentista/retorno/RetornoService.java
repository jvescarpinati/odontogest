package br.ufu.pds.dentista.retorno;

import br.ufu.pds.dentista.agendamento.StatusAgendamento;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;
import br.ufu.pds.dentista.retorno.RetornoDtos.ContatoRequest;
import br.ufu.pds.dentista.retorno.RetornoDtos.ContatoResponse;
import br.ufu.pds.dentista.retorno.RetornoDtos.OrtodonticoResponse;
import br.ufu.pds.dentista.retorno.RetornoDtos.PacienteRetornoResponse;
import br.ufu.pds.dentista.tratamento.PlanoTratamento;
import br.ufu.pds.dentista.tratamento.StatusPlanoTratamento;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * US08 - Alertas de retorno e manutenções periódicas.
 * Os métodos recebem "agora" como parâmetro para que os testes possam fixar a data.
 */
@Service
public class RetornoService {

    public static final int MESES_PADRAO = 6;
    public static final int DIAS_MANUTENCAO_PADRAO = 30;

    private static final Set<StatusAgendamento> CONSULTA_ATIVA =
            Set.of(StatusAgendamento.AGENDADA, StatusAgendamento.CONFIRMADA);

    private final RetornoRepository retornoRepository;
    private final ContatoRetornoRepository contatoRepository;
    private final PacienteRepository pacienteRepository;

    public RetornoService(RetornoRepository retornoRepository,
                          ContatoRetornoRepository contatoRepository,
                          PacienteRepository pacienteRepository) {
        this.retornoRepository = retornoRepository;
        this.contatoRepository = contatoRepository;
        this.pacienteRepository = pacienteRepository;
    }

    /**
     * Pacientes sem consulta realizada há mais de {@code meses} meses.
     *
     * @param incluirNuncaConsultados inclui quem nunca teve consulta realizada
     * @param ocultarComConsultaMarcada esconde quem já tem uma próxima consulta agendada/confirmada
     */
    @Transactional(readOnly = true)
    public List<PacienteRetornoResponse> pacientesParaRetorno(int meses,
                                                              boolean incluirNuncaConsultados,
                                                              boolean ocultarComConsultaMarcada,
                                                              LocalDateTime agora) {
        if (meses < 1 || meses > 60) {
            throw new IllegalArgumentException("O período deve ser de 1 a 60 meses.");
        }

        List<UltimaConsulta> candidatos = retornoRepository
                .pacientesSemConsultaDesde(agora.minusMonths(meses), StatusAgendamento.REALIZADA)
                .stream()
                .filter(u -> incluirNuncaConsultados || u.ultimaConsulta() != null)
                .toList();
        if (candidatos.isEmpty()) return List.of();

        List<Long> ids = candidatos.stream().map(UltimaConsulta::pacienteId).toList();
        Map<Long, LocalDateTime> proximas = proximasConsultas(ids, agora);
        Map<Long, ContatoResponse> contatos = ultimosContatos(ids);

        return candidatos.stream()
                .filter(u -> !(ocultarComConsultaMarcada && proximas.containsKey(u.pacienteId())))
                .map(u -> new PacienteRetornoResponse(
                        u.pacienteId(), u.nome(), u.cpf(), u.telefone(),
                        u.ultimaConsulta(),
                        u.ultimaConsulta() == null ? null
                                : ChronoUnit.MONTHS.between(u.ultimaConsulta(), agora),
                        proximas.get(u.pacienteId()),
                        contatos.get(u.pacienteId())))
                .toList();
    }

    /**
     * Tratamentos ortodônticos ativos sem manutenção há mais de {@code dias} dias.
     * Manutenção = consulta REALIZADA vinculada a uma etapa do plano OU evolução
     * clínica registrada no plano. Sem nenhuma das duas, conta desde a criação do plano.
     */
    @Transactional(readOnly = true)
    public List<OrtodonticoResponse> ortodonticosSemManutencao(int dias, LocalDateTime agora) {
        if (dias < 1 || dias > 365) {
            throw new IllegalArgumentException("O período deve ser de 1 a 365 dias.");
        }

        List<PlanoTratamento> planos = retornoRepository.planosOrtodonticosAtivos(StatusPlanoTratamento.ATIVO);
        if (planos.isEmpty()) return List.of();

        List<Long> planoIds = planos.stream().map(PlanoTratamento::getId).toList();
        Map<Long, LocalDateTime> evolucoes = paraMapa(retornoRepository.ultimaEvolucaoPorPlano(planoIds));
        Map<Long, LocalDateTime> consultas = paraMapa(
                retornoRepository.ultimaConsultaPorPlano(planoIds, StatusAgendamento.REALIZADA));

        LocalDateTime limite = agora.minusDays(dias);
        List<PlanoTratamento> atrasados = planos.stream()
                .filter(pl -> referencia(pl, evolucoes, consultas).isBefore(limite))
                .toList();
        if (atrasados.isEmpty()) return List.of();

        List<Long> pacienteIds = atrasados.stream().map(pl -> pl.getPaciente().getId()).distinct().toList();
        Map<Long, LocalDateTime> proximas = proximasConsultas(pacienteIds, agora);
        Map<Long, ContatoResponse> contatos = ultimosContatos(pacienteIds);

        return atrasados.stream()
                .map(pl -> {
                    Paciente p = pl.getPaciente();
                    LocalDateTime ultima = maisRecente(evolucoes.get(pl.getId()), consultas.get(pl.getId()));
                    long diasSem = ChronoUnit.DAYS.between(referencia(pl, evolucoes, consultas).toLocalDate(),
                            agora.toLocalDate());
                    return new OrtodonticoResponse(
                            pl.getId(), pl.getTitulo(), p.getId(), p.getNome(), p.getTelefone(),
                            ultima, pl.getCriadoEm(), diasSem,
                            proximas.get(p.getId()), contatos.get(p.getId()));
                })
                .sorted(Comparator.comparingLong(OrtodonticoResponse::diasSemManutencao).reversed())
                .toList();
    }

    @Transactional
    public ContatoResponse registrarContato(ContatoRequest req, LocalDateTime agora) {
        Paciente paciente = pacienteRepository.findByIdAndAtivoTrue(req.pacienteId())
                .orElseThrow(() -> new NaoEncontradoException("Paciente não encontrado"));
        String observacao = req.observacao() == null || req.observacao().isBlank() ? null : req.observacao().strip();
        ContatoRetorno contato = new ContatoRetorno(paciente, req.status(), observacao, agora);
        return ContatoResponse.de(contatoRepository.save(contato));
    }

    @Transactional(readOnly = true)
    public List<ContatoResponse> historicoContatos(Long pacienteId) {
        pacienteRepository.findByIdAndAtivoTrue(pacienteId)
                .orElseThrow(() -> new NaoEncontradoException("Paciente não encontrado"));
        return contatoRepository.findByPacienteIdOrderByRegistradoEmDescIdDesc(pacienteId)
                .stream().map(ContatoResponse::de).toList();
    }

    // ---------- auxiliares ----------

    /** Data a partir da qual se conta o tempo sem manutenção. */
    private static LocalDateTime referencia(PlanoTratamento pl,
                                            Map<Long, LocalDateTime> evolucoes,
                                            Map<Long, LocalDateTime> consultas) {
        LocalDateTime ultima = maisRecente(evolucoes.get(pl.getId()), consultas.get(pl.getId()));
        return ultima != null ? ultima : pl.getCriadoEm();
    }

    static LocalDateTime maisRecente(LocalDateTime a, LocalDateTime b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }

    private Map<Long, LocalDateTime> proximasConsultas(Collection<Long> pacienteIds, LocalDateTime agora) {
        return paraMapa(retornoRepository.proximasConsultas(pacienteIds, CONSULTA_ATIVA, agora));
    }

    /** Último contato de cada paciente (a lista vem do mais recente para o mais antigo). */
    private Map<Long, ContatoResponse> ultimosContatos(Collection<Long> pacienteIds) {
        Map<Long, ContatoResponse> ultimos = new HashMap<>();
        for (ContatoRetorno c : contatoRepository.contatosDosPacientes(pacienteIds)) {
            ultimos.putIfAbsent(c.getPaciente().getId(), ContatoResponse.de(c));
        }
        return ultimos;
    }

    private static Map<Long, LocalDateTime> paraMapa(List<Object[]> linhas) {
        Map<Long, LocalDateTime> mapa = new HashMap<>();
        for (Object[] linha : linhas) {
            mapa.put((Long) linha[0], (LocalDateTime) linha[1]);
        }
        return mapa;
    }
}
