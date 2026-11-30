import { useEffect, useState } from 'react';
import { agendamentosApi } from '../api.js';
import { formatarDataHora } from '../utils/formatters.js';
import { STATUS_AGENDAMENTO, agoraIso, horaDe } from '../utils/agenda.js';

/**
 * US04 - Consultas do paciente, exibidas no prontuário.
 * Separa as próximas consultas do histórico.
 */
export default function ConsultasPaciente({ pacienteId, onAgendar }) {
  const [consultas, setConsultas] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState('');

  useEffect(() => {
    agendamentosApi
      .listarPorPaciente(pacienteId)
      .then(setConsultas)
      .catch((e) => setErro(e.message))
      .finally(() => setCarregando(false));
  }, [pacienteId]);

  const agora = agoraIso();
  const proximas = consultas.filter(
    (c) => c.dataHoraInicio >= agora && (c.status === 'AGENDADA' || c.status === 'CONFIRMADA')
  );
  const historico = consultas.filter((c) => !proximas.includes(c)).reverse();

  return (
    <section>
      <div className="secao-topo">
        <h2>Consultas</h2>
        <button className="btn" onClick={() => onAgendar(pacienteId)}>+ Agendar consulta</button>
      </div>

      {erro && <div className="alerta erro">{erro}</div>}

      {carregando ? (
        <p className="vazio">Carregando...</p>
      ) : consultas.length === 0 ? (
        <p className="vazio">Nenhuma consulta agendada para este paciente.</p>
      ) : (
        <>
          <ListaConsultas titulo="Próximas" itens={proximas} vazio="Nenhuma consulta futura." />
          {historico.length > 0 && <ListaConsultas titulo="Histórico" itens={historico} />}
        </>
      )}
    </section>
  );
}

function ListaConsultas({ titulo, itens, vazio }) {
  return (
    <div className="lista-consultas">
      <h3>{titulo}</h3>
      {itens.length === 0 ? (
        <p className="nota">{vazio}</p>
      ) : (
        <ul>
          {itens.map((c) => (
            <li key={c.id} className={`agendamento ${c.status.toLowerCase()}`}>
              <span className="mono">
                {formatarDataHora(c.dataHoraInicio)} – {horaDe(c.dataHoraFim)}
              </span>
              <span className={`selo status-${c.status.toLowerCase()}`}>{STATUS_AGENDAMENTO[c.status]}</span>
              {c.observacoes && <span className="nota">{c.observacoes}</span>}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
