package br.ufu.pds.dentista.tratamento;

import br.ufu.pds.dentista.common.ConflitoException;
import br.ufu.pds.dentista.common.NaoEncontradoException;
import br.ufu.pds.dentista.paciente.Paciente;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "plano_tratamento")
public class PlanoTratamento {

    /** US06: limite de parcelas por plano. */
    public static final int MAX_PARCELAS = 60;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String titulo;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "paciente_id", nullable = false)
    private Paciente paciente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatusPlanoTratamento status =
            StatusPlanoTratamento.EM_ELABORACAO;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    /**
     * US08: tratamento ortodôntico (aparelho), que exige manutenção periódica.
     * O default no banco permite adicionar a coluna em tabelas que já têm planos.
     */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean ortodontico = false;

    /**
     * Set (e não List) porque as etapas são carregadas na mesma consulta que as
     * parcelas. Numa List, cada etapa seria repetida uma vez por parcela.
     */
    @OneToMany(
        mappedBy = "plano",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    @OrderBy("ordem ASC")
    private Set<EtapaTratamento> etapas = new LinkedHashSet<>();

    /** US06: valor total do plano; null enquanto o financeiro não for definido. */
    @Column(name = "valor_total", precision = 12, scale = 2)
    private BigDecimal valorTotal;

    /** US06: desconto em reais aplicado sobre o valor total. */
    @Column(precision = 12, scale = 2)
    private BigDecimal desconto;

    /** Set pelo mesmo motivo das etapas. A ordem é garantida pelo @OrderBy. */
    @OneToMany(
        mappedBy = "plano",
        cascade = CascadeType.ALL,
        orphanRemoval = true
    )
    @OrderBy("numero ASC")
    private Set<ParcelaPagamento> parcelas = new LinkedHashSet<>();

    protected PlanoTratamento() {}

    public PlanoTratamento(String titulo, Paciente paciente) {
        this(titulo, paciente, false);
    }

    public PlanoTratamento(String titulo, Paciente paciente, boolean ortodontico) {
        this.titulo = titulo;
        this.paciente = paciente;
        this.ortodontico = ortodontico;
    }

    @PrePersist
    void aoCriar() {
        criadoEm = LocalDateTime.now();
    }

    public void adicionarEtapa(String procedimento) {
        verificarEmElaboracao();

        int ordem = etapas.size() + 1;
        etapas.add(new EtapaTratamento(this, procedimento, ordem));
    }

    /** Remove a etapa e renumera as restantes, mantendo a sequência. */
    public void removerEtapa(EtapaTratamento etapa) {
        verificarEmElaboracao();
        etapas.remove(etapa);

        int ordem = 1;
        for (EtapaTratamento restante : etapas) {
            restante.alterarOrdem(ordem++);
        }
    }

    public void verificarEmElaboracao() {
        if (status != StatusPlanoTratamento.EM_ELABORACAO) {
            throw new ConflitoException(
                "O plano precisa estar em elaboração."
            );
        }
    }

    public void alterarStatus(StatusPlanoTratamento novoStatus) {
        this.status = novoStatus;
    }

    /** US05: só é possível concluir etapas de um plano em execução. */
    public void verificarAtivo() {
        if (status != StatusPlanoTratamento.ATIVO) {
            throw new ConflitoException(
                "Só é possível concluir etapas de um plano ativo."
            );
        }
    }

    /** US05: progresso calculado dinamicamente a partir das etapas. */
    public ProgressoTratamento calcularProgresso() {
        int concluidas = (int) etapas.stream()
            .filter(EtapaTratamento::isConcluida)
            .count();

        return ProgressoTratamento.calcular(
            concluidas, etapas.size(), status
        );
    }

    /**
     * US06: define valor total, desconto e parcelamento.
     * Gera as parcelas com vencimentos mensais a partir do primeiro vencimento.
     * Não é permitido redefinir o financeiro depois que alguma parcela foi paga.
     */
    public void definirFinanceiro(
            BigDecimal valorTotal,
            BigDecimal desconto,
            int numeroParcelas,
            LocalDate primeiroVencimento) {

        if (valorTotal == null) {
            throw new IllegalArgumentException("O valor total é obrigatório.");
        }
        BigDecimal total = valorTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal desc = (desconto == null ? BigDecimal.ZERO : desconto)
            .setScale(2, RoundingMode.HALF_UP);

        if (total.signum() <= 0) {
            throw new IllegalArgumentException("O valor total deve ser maior que zero.");
        }
        if (desc.signum() < 0) {
            throw new IllegalArgumentException("O desconto não pode ser negativo.");
        }
        if (desc.compareTo(total) >= 0) {
            throw new IllegalArgumentException(
                "O desconto deve ser menor que o valor total."
            );
        }
        if (numeroParcelas < 1 || numeroParcelas > MAX_PARCELAS) {
            throw new IllegalArgumentException(
                "O número de parcelas deve estar entre 1 e " + MAX_PARCELAS + "."
            );
        }
        if (primeiroVencimento == null) {
            throw new IllegalArgumentException(
                "A data do primeiro vencimento é obrigatória."
            );
        }
        if (parcelas.stream().anyMatch(ParcelaPagamento::isPaga)) {
            throw new ConflitoException(
                "Não é possível alterar o financeiro: já há parcelas pagas."
            );
        }

        BigDecimal valorFinal = total.subtract(desc);

        this.valorTotal = total;
        this.desconto = desc;

        parcelas.clear();
        BigDecimal[] valores = dividirEmParcelas(valorFinal, numeroParcelas);
        for (int i = 0; i < numeroParcelas; i++) {
            parcelas.add(new ParcelaPagamento(
                this, i + 1, valores[i], primeiroVencimento.plusMonths(i)
            ));
        }
    }

    /** US06: divide o total em parcelas de centavos exatos; a sobra vai para a 1ª. */
    static BigDecimal[] dividirEmParcelas(BigDecimal total, int numeroParcelas) {
        BigDecimal base = total.divide(
            BigDecimal.valueOf(numeroParcelas), 2, RoundingMode.DOWN
        );
        BigDecimal sobra = total.subtract(
            base.multiply(BigDecimal.valueOf(numeroParcelas))
        );

        BigDecimal[] valores = new BigDecimal[numeroParcelas];
        Arrays.fill(valores, base);
        valores[0] = base.add(sobra);
        return valores;
    }

    /** US06: registra a baixa de uma parcela deste plano. */
    public void darBaixaParcela(
            Long parcelaId,
            FormaPagamento forma,
            LocalDate dataPagamento,
            LocalDate hoje) {

        ParcelaPagamento parcela = parcelas.stream()
            .filter(p -> p.getId().equals(parcelaId))
            .findFirst()
            .orElseThrow(() -> new NaoEncontradoException(
                "Parcela não encontrada neste plano."
            ));

        parcela.darBaixa(forma, dataPagamento, hoje);
    }

    public boolean possuiFinanceiro() {
        return valorTotal != null;
    }

    public Long getId() { return id; }
    public String getTitulo() { return titulo; }
    public Paciente getPaciente() { return paciente; }
    public StatusPlanoTratamento getStatus() { return status; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public boolean isOrtodontico() { return ortodontico; }
    /** Cópia somente leitura: as etapas só mudam pelos métodos do plano. */
    public List<EtapaTratamento> getEtapas() { return List.copyOf(etapas); }
    public BigDecimal getValorTotal() { return valorTotal; }
    public BigDecimal getDesconto() { return desconto; }
    public Set<ParcelaPagamento> getParcelas() { return parcelas; }
}
