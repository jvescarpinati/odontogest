/**
 * US05 - Barra de progresso percentual do plano de tratamento.
 * Recebe o objeto "progresso" calculado pelo backend:
 * { etapasConcluidas, totalEtapas, percentual, sugerirConclusao }
 */
export default function BarraProgresso({ progresso }) {
  const { etapasConcluidas = 0, totalEtapas = 0, percentual = 0 } = progresso ?? {};
  const valor = Math.min(100, Math.max(0, percentual));
  const completo = totalEtapas > 0 && etapasConcluidas === totalEtapas;

  return (
    <div className="progresso">
      <div
        className="progresso-trilho"
        role="progressbar"
        aria-label="Progresso do tratamento"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={valor}
      >
        <div
          className={`progresso-barra${completo ? ' completo' : ''}`}
          style={{ width: `${valor}%` }}
        />
      </div>
      <span className="progresso-texto">
        {totalEtapas === 0
          ? 'Nenhuma etapa cadastrada'
          : `${etapasConcluidas} de ${totalEtapas} etapas concluídas (${valor}%)`}
      </span>
    </div>
  );
}
