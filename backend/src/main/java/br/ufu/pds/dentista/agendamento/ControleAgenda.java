package br.ufu.pds.dentista.agendamento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * US04 - Registro único usado como trava da agenda.
 * Não guarda dados: existe apenas para ser bloqueado no banco.
 */
@Entity
@Table(name = "controle_agenda")
public class ControleAgenda {

    static final Long ID_UNICO = 1L;

    @Id
    @Column(nullable = false)
    private Long id = ID_UNICO;

    protected ControleAgenda() { }

    static ControleAgenda novo() {
        return new ControleAgenda();
    }

    public Long getId() { return id; }
}
