
package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.agendamento.AgendamentoRepository;
import br.ufu.pds.dentista.evolucao.EvolucaoClinica;
import br.ufu.pds.dentista.evolucao.EvolucaoClinicaRepository;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class PlanoTratamentoService {

    private final PlanoTratamentoRepository planoRepository;
    private final PacienteRepository pacienteRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final EvolucaoClinicaRepository evolucaoRepository;

    public PlanoTratamentoService(
            PlanoTratamentoRepository planoRepository,
            PacienteRepository pacienteRepository,
            AgendamentoRepository agendamentoRepository,
            EvolucaoClinicaRepository evolucaoRepository) {

        this.planoRepository = planoRepository;
        this.pacienteRepository = pacienteRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.evolucaoRepository = evolucaoRepository;
    }

    /**
     * US05: conclui uma etapa do plano e registra a nota de evolução clínica
     * (observações em texto livre, opcionais) no diário do paciente.
     */
    @Transactional
    public PlanoTratamento concluirEtapa(
            Long planoId, Long etapaId, String observacoes) {

        PlanoTratamento plano = buscar(planoId);
        plano.verificarAtivo();

        EtapaTratamento etapa = plano.getEtapas().stream()
            .filter(e -> e.getId().equals(etapaId))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException(
                "Etapa não encontrada neste plano."
            ));

        String texto = (observacoes == null || observacoes.isBlank())
            ? null
            : observacoes.trim();

        if (texto != null
                && texto.length() > EvolucaoClinica.TAMANHO_MAXIMO_TEXTO) {
            throw new IllegalArgumentException(
                "As observações devem ter no máximo "
                + EvolucaoClinica.TAMANHO_MAXIMO_TEXTO + " caracteres."
            );
        }

        LocalDateTime agora = LocalDateTime.now();
        etapa.concluir(agora);

        evolucaoRepository.save(
            new EvolucaoClinica(plano, etapa, texto, agora)
        );

        return planoRepository.save(plano);
    }

    @Transactional
    public PlanoTratamento criar(String titulo, Long pacienteId) {
        return criar(titulo, pacienteId, false);
    }

    /** US08: permite marcar o plano como ortodôntico na criação. */
    @Transactional
    public PlanoTratamento criar(String titulo, Long pacienteId, boolean ortodontico) {

        if (titulo == null || titulo.isBlank()) {
            throw new IllegalArgumentException(
                "O título do plano é obrigatório."
            );
        }

        Paciente paciente = pacienteRepository.findById(pacienteId)
            .orElseThrow(() -> new NoSuchElementException(
                "Paciente não encontrado."
            ));

        PlanoTratamento plano =
            new PlanoTratamento(titulo.trim(), paciente, ortodontico);

        return planoRepository.save(plano);
    }

    @Transactional(readOnly = true)
    public PlanoTratamento buscar(Long id) {

        return planoRepository.findById(id)
            .orElseThrow(() -> new NoSuchElementException(
                "Plano de tratamento não encontrado."
            ));
    }

    @Transactional(readOnly = true)
    public List<PlanoTratamento> listarPorPaciente(Long pacienteId) {

        return planoRepository.findByPacienteId(pacienteId);
    }

    @Transactional
    public PlanoTratamento adicionarEtapa(
            Long planoId, String procedimento) {

        PlanoTratamento plano = buscar(planoId);

        if (procedimento == null || procedimento.isBlank()) {
            throw new IllegalArgumentException(
                "O procedimento é obrigatório."
            );
        }

        plano.adicionarEtapa(procedimento.trim());

        return planoRepository.save(plano);
    }

    @Transactional
    public PlanoTratamento alterarStatus(
            Long planoId, StatusPlanoTratamento status) {

        PlanoTratamento plano = buscar(planoId);

        if (status == null) {
            throw new IllegalArgumentException(
                "O status é obrigatório."
            );
        }

        plano.alterarStatus(status);

        return planoRepository.save(plano);
    }

    @Transactional
    public PlanoTratamento reordenarEtapas(
            Long planoId, List<Long> idsOrdenados) {

        PlanoTratamento plano = buscar(planoId);
        plano.verificarEmElaboracao();

        List<EtapaTratamento> etapas = plano.getEtapas();

        if (idsOrdenados == null ||
            idsOrdenados.size() != etapas.size() ||
            idsOrdenados.stream().distinct().count() != etapas.size()) {

            throw new IllegalArgumentException(
                "A lista deve conter todas as etapas, sem repetição."
            );
        }

        for (Long id : idsOrdenados) {

            boolean existe = etapas.stream()
                .anyMatch(etapa -> etapa.getId().equals(id));

            if (!existe) {
                throw new IllegalArgumentException(
                    "Etapa não pertence ao plano."
                );
            }
        }

        for (int i = 0; i < idsOrdenados.size(); i++) {

            Long id = idsOrdenados.get(i);

            for (EtapaTratamento etapa : etapas) {

                if (etapa.getId().equals(id)) {
                    etapa.alterarOrdem(i + 1);
                    break;
                }
            }
        }

        return planoRepository.save(plano);
    }

    @Transactional
    public PlanoTratamento removerEtapa(
            Long planoId, Long etapaId) {

        PlanoTratamento plano = buscar(planoId);

        // Só permite remover etapas de planos em elaboração.
        plano.verificarEmElaboracao();

        // Confere se a etapa realmente pertence ao plano.
        EtapaTratamento alvo = plano.getEtapas().stream()
            .filter(etapa -> etapa.getId().equals(etapaId))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException(
                "Etapa não encontrada neste plano."
            ));

        // US05: etapa concluída faz parte do diário clínico e não pode sumir.
        if (alvo.isConcluida()) {
            throw new IllegalStateException(
                "Não é possível remover uma etapa já concluída."
            );
        }

        // Integração US03 + US04:
        // impede excluir uma etapa vinculada a um agendamento.
        if (agendamentoRepository.existsByEtapaId(etapaId)) {
            throw new IllegalStateException(
                "Não é possível remover uma etapa vinculada a um agendamento."
            );
        }

        // Remove a etapa do plano.
        plano.getEtapas()
            .removeIf(etapa -> etapa.getId().equals(etapaId));

        // Reorganiza a ordem das etapas restantes.
        int ordem = 1;

        for (EtapaTratamento etapa : plano.getEtapas()) {
            etapa.alterarOrdem(ordem++);
        }

        return planoRepository.save(plano);
    }

    /** US06: define o financeiro do plano (valor, desconto e parcelamento). */
    @Transactional
    public PlanoTratamento definirFinanceiro(
            Long planoId,
            BigDecimal valorTotal,
            BigDecimal desconto,
            Integer numeroParcelas,
            LocalDate primeiroVencimento) {

        PlanoTratamento plano = buscar(planoId);

        if (numeroParcelas == null) {
            throw new IllegalArgumentException(
                "O número de parcelas é obrigatório."
            );
        }

        plano.definirFinanceiro(
            valorTotal, desconto, numeroParcelas, primeiroVencimento
        );

        return planoRepository.save(plano);
    }

    /** US06: registra o pagamento de uma parcela. Sem data informada, usa hoje. */
    @Transactional
    public PlanoTratamento darBaixaParcela(
            Long planoId,
            Long parcelaId,
            FormaPagamento formaPagamento,
            LocalDate dataPagamento) {

        PlanoTratamento plano = buscar(planoId);
        LocalDate hoje = LocalDate.now();

        plano.darBaixaParcela(
            parcelaId,
            formaPagamento,
            dataPagamento == null ? hoje : dataPagamento,
            hoje
        );

        return planoRepository.save(plano);
    }
}
