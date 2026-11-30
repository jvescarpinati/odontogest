package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.agendamento.Agendamento;
import br.ufu.pds.dentista.paciente.Paciente;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * US07 - Documento emitido (receita, atestado ou orientações).
 * Guarda o texto final e uma "fotografia" do dentista responsável no momento
 * da emissão: se a configuração mudar depois, os documentos antigos continuam
 * mostrando quem de fato os assinou.
 */
@Entity
@Table(name = "documento_emitido",
       indexes = @Index(name = "idx_documento_paciente_data", columnList = "paciente_id, emitido_em"))
public class DocumentoEmitido {

    public static final int TAMANHO_MAXIMO_TEXTO = 5000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    /** Consulta à qual o documento se refere (opcional). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agendamento_id")
    private Agendamento agendamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private ModeloDocumento modelo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String texto;

    @Column(name = "dentista_nome", nullable = false, length = 150)
    private String dentistaNome;

    @Column(name = "dentista_cro", nullable = false, length = 40)
    private String dentistaCro;

    @Column(name = "emitido_em", nullable = false, updatable = false)
    private LocalDateTime emitidoEm;

    protected DocumentoEmitido() { }

    public DocumentoEmitido(Paciente paciente, Agendamento agendamento, ModeloDocumento modelo,
                            String texto, String dentistaNome, String dentistaCro,
                            LocalDateTime emitidoEm) {
        this.paciente = paciente;
        this.agendamento = agendamento;
        this.modelo = modelo;
        this.texto = texto;
        this.dentistaNome = dentistaNome;
        this.dentistaCro = dentistaCro;
        this.emitidoEm = emitidoEm;
    }

    public Long getId() { return id; }
    public Paciente getPaciente() { return paciente; }
    public Agendamento getAgendamento() { return agendamento; }
    public ModeloDocumento getModelo() { return modelo; }
    public String getTexto() { return texto; }
    public String getDentistaNome() { return dentistaNome; }
    public String getDentistaCro() { return dentistaCro; }
    public LocalDateTime getEmitidoEm() { return emitidoEm; }
}
