
package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.common.ConflitoException;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.paciente.Paciente;
import br.ufu.pds.dentista.paciente.PacienteRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.math.BigDecimal;
import java.time.LocalDate;

@Service
public class PlanoTratamentoService {

    private final PlanoTratamentoRepository planoRepository;
    private final PacienteRepository pacienteRepository;
    private final ConsultasDaEtapa consultasDaEtapa;
    private final RegistroDeEvolucao registroDeEvolucao;

    public PlanoTratamentoService(
            PlanoTratamentoRepository planoRepository,
            PacienteRepository pacienteRepository,
            ConsultasDaEtapa consultasDaEtapa,
            RegistroDeEvolucao registroDeEvolucao) {

        this.planoRepository = planoRepository;
        this.pacienteRepository = pacienteRepository;
        this.consultasDaEtapa = consultasDaEtapa;
        this.registroDeEvolucao = registroDeEvolucao;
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
            .orElseThrow(() -> new NaoEncontradoException(
                "Etapa não encontrada neste plano."
            ));

        etapa.verificarPendente();

        LocalDateTime agora = LocalDateTime.now();
        registroDeEvolucao.registrar(plano, etapa, observacoes, agora);
        etapa.concluir(agora);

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
            .orElseThrow(() -> new NaoEncontradoException(
                "Paciente não encontrado."
            ));

        PlanoTratamento plano =
            new PlanoTratamento(titulo.trim(), paciente, ortodontico);

        return planoRepository.save(plano);
    }

    @Transactional(readOnly = true)
    public PlanoTratamento buscar(Long id) {

        return planoRepository.findById(id)
            .orElseThrow(() -> new NaoEncontradoException(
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
            .orElseThrow(() -> new NaoEncontradoException(
                "Etapa não encontrada neste plano."
            ));

        // US05: etapa concluída faz parte do diário clínico e não pode sumir.
        if (alvo.isConcluida()) {
            throw new ConflitoException(
                "Não é possível remover uma etapa já concluída."
            );
        }

        // Integração US03 + US04:
        // impede excluir uma etapa vinculada a um agendamento.
        if (consultasDaEtapa.existeConsultaVinculada(etapaId)) {
            throw new ConflitoException(
                "Não é possível remover uma etapa vinculada a um agendamento."
            );
        }

        // Remove a etapa e reorganiza a ordem das restantes.
        plano.removerEtapa(alvo);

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
