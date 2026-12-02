package br.ufu.pds.dentista.evolucao;

import br.ufu.pds.dentista.tratamento.EtapaTratamento;
import br.ufu.pds.dentista.tratamento.PlanoTratamento;
import br.ufu.pds.dentista.tratamento.RegistroDeEvolucao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** US05 - Registro e consulta das notas de evolução clínica. */
@Service
public class EvolucaoClinicaService implements RegistroDeEvolucao {

    private final EvolucaoClinicaRepository repository;

    public EvolucaoClinicaService(EvolucaoClinicaRepository repository) {
        this.repository = repository;
    }

    /** As observações são opcionais e têm tamanho máximo. */
    @Override
    @Transactional
    public void registrar(
            PlanoTratamento plano,
            EtapaTratamento etapa,
            String observacoes,
            LocalDateTime registradaEm) {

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

        repository.save(new EvolucaoClinica(plano, etapa, texto, registradaEm));
    }

    /** Linha do tempo do paciente, em ordem cronológica. */
    @Transactional(readOnly = true)
    public List<EvolucaoClinicaResponse> linhaDoTempo(Long pacienteId) {
        return repository
            .findByPlanoPacienteIdOrderByRegistradaEmAscIdAsc(pacienteId)
            .stream()
            .map(EvolucaoClinicaResponse::from)
            .toList();
    }
}
