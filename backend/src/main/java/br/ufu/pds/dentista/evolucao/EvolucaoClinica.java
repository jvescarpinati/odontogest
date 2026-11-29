package br.ufu.pds.dentista.evolucao;

import br.ufu.pds.dentista.tratamento.EtapaTratamento;
import br.ufu.pds.dentista.tratamento.PlanoTratamento;
import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * US05 - Nota de evolução clínica registrada ao concluir uma etapa.
 * Cada registro é uma entrada do diário clínico (linha do tempo do prontuário).
 */
@Entity
@Table(name = "evolucao_clinica")
public class EvolucaoClinica {

    public static final int TAMANHO_MAXIMO_TEXTO = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "plano_id", nullable = false)
    private PlanoTratamento plano;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "etapa_id", nullable = false)
    private EtapaTratamento etapa;

    /** Observações em texto livre (opcional). */
    @Column(columnDefinition = "TEXT")
    private String texto;

    @Column(name = "registrada_em", nullable = false, updatable = false)
    private LocalDateTime registradaEm;

    protected EvolucaoClinica() {}

    public EvolucaoClinica(
            PlanoTratamento plano,
            EtapaTratamento etapa,
            String texto,
            LocalDateTime registradaEm) {

        this.plano = plano;
        this.etapa = etapa;
        this.texto = texto;
        this.registradaEm = registradaEm;
    }

    public Long getId() { return id; }
    public PlanoTratamento getPlano() { return plano; }
    public EtapaTratamento getEtapa() { return etapa; }
    public String getTexto() { return texto; }
    public LocalDateTime getRegistradaEm() { return registradaEm; }
}
