package br.ufu.pds.dentista.tratamento;

/**
 * US05 - Progresso percentual de um plano de tratamento.
 *
 * percentual = etapas concluídas / total de etapas (arredondado para inteiro).
 * sugerirConclusao fica verdadeiro quando todas as etapas foram finalizadas
 * e o plano ainda não foi marcado como CONCLUIDO.
 */
public record ProgressoTratamento(
    int etapasConcluidas,
    int totalEtapas,
    int percentual,
    boolean sugerirConclusao
) {

    public static ProgressoTratamento calcular(
            int etapasConcluidas,
            int totalEtapas,
            StatusPlanoTratamento statusPlano) {

        if (totalEtapas < 0 || etapasConcluidas < 0
                || etapasConcluidas > totalEtapas) {
            throw new IllegalArgumentException(
                "Quantidade de etapas inválida para o cálculo de progresso."
            );
        }

        int percentual = totalEtapas == 0
            ? 0
            : (int) Math.round(etapasConcluidas * 100.0 / totalEtapas);

        boolean todasConcluidas =
            totalEtapas > 0 && etapasConcluidas == totalEtapas;

        boolean sugerirConclusao = todasConcluidas
            && statusPlano != StatusPlanoTratamento.CONCLUIDO;

        return new ProgressoTratamento(
            etapasConcluidas, totalEtapas, percentual, sugerirConclusao
        );
    }
}
