import { formatarDataHora } from '../utils/formatters.js';

/**
 * US05 - Linha do tempo com o histórico cronológico das evoluções clínicas.
 * A API já devolve em ordem cronológica; ordenamos de novo por segurança.
 */
export default function LinhaDoTempo({ evolucoes = [] }) {
  if (evolucoes.length === 0) {
    return <p className="vazio">Nenhuma evolução clínica registrada ainda.</p>;
  }

  const ordenadas = [...evolucoes].sort(
    (a, b) => a.registradaEm.localeCompare(b.registradaEm) || a.id - b.id
  );

  return (
    <ol className="timeline" aria-label="Linha do tempo clínica">
      {ordenadas.map((ev) => (
        <li key={ev.id} className="timeline-item">
          <div className="timeline-data">{formatarDataHora(ev.registradaEm)}</div>
          <div className="timeline-corpo">
            <strong>{ev.procedimento}</strong>
            <span className="timeline-plano"> · {ev.planoTitulo}</span>
            <p className={ev.texto ? '' : 'sem-texto'}>
              {ev.texto || 'Etapa concluída sem observações.'}
            </p>
          </div>
        </li>
      ))}
    </ol>
  );
}
