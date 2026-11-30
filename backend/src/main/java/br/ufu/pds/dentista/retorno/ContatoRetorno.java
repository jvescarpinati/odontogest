package br.ufu.pds.dentista.retorno;

import br.ufu.pds.dentista.paciente.Paciente;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * US08 - Registro de um contato da recepção com o paciente (ligação, mensagem).
 * Cada contato é uma linha nova: o painel mostra o mais recente e o histórico
 * fica preservado.
 */
@Entity
@Table(name = "contato_retorno",
       indexes = @Index(name = "idx_contato_paciente_data", columnList = "paciente_id, registrado_em"))
public class ContatoRetorno {

    public static final int TAMANHO_MAXIMO_OBSERVACAO = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusContato status;

    @Column(length = TAMANHO_MAXIMO_OBSERVACAO)
    private String observacao;

    @Column(name = "registrado_em", nullable = false, updatable = false)
    private LocalDateTime registradoEm;

    protected ContatoRetorno() { }

    public ContatoRetorno(Paciente paciente, StatusContato status, String observacao, LocalDateTime registradoEm) {
        this.paciente = paciente;
        this.status = status;
        this.observacao = observacao;
        this.registradoEm = registradoEm;
    }

    public Long getId() { return id; }
    public Paciente getPaciente() { return paciente; }
    public StatusContato getStatus() { return status; }
    public String getObservacao() { return observacao; }
    public LocalDateTime getRegistradoEm() { return registradoEm; }
}
