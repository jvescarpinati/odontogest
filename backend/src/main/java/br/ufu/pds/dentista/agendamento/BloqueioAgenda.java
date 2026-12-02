package br.ufu.pds.dentista.agendamento;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * US04 - Faz as alterações da agenda acontecerem uma de cada vez.
 *
 * Verificar o conflito e salvar são dois passos. Sem a trava, duas requisições
 * simultâneas poderiam passar pela verificação antes de qualquer uma salvar.
 */
@Component
public class BloqueioAgenda implements ApplicationRunner {

    private final ControleAgendaRepository repository;

    public BloqueioAgenda(ControleAgendaRepository repository) {
        this.repository = repository;
    }

    /** Cria o registro da trava na primeira vez que o sistema é iniciado. */
    @Override
    public void run(ApplicationArguments args) {
        if (!repository.existsById(ControleAgenda.ID_UNICO)) {
            repository.save(ControleAgenda.novo());
        }
    }

    /**
     * Deve ser chamado antes de ler os dados que serão verificados ou alterados.
     * A trava é liberada no fim da transação de quem chamou.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void adquirir() {
        repository.bloquear(ControleAgenda.ID_UNICO)
                .orElseThrow(() -> new IllegalStateException(
                        "O registro de controle da agenda não foi criado."
                ));
    }
}
