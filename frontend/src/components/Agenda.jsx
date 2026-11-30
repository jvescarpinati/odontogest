import { useCallback, useEffect, useState } from 'react';
import { agendamentosApi } from '../api.js';
import { formatarData, hojeIso } from '../utils/formatters.js';
import {
  STATUS_AGENDAMENTO,
  acoesPermitidas,
  agruparPorDia,
  horaDe,
  inicioDaSemana,
  montarDataHora,
  rotuloDia,
  somarDias,
} from '../utils/agenda.js';

/**
 * US04 - Agenda semanal de consultas.
 * Mostra os agendamentos da semana (segunda a domingo), agrupados por dia,
 * com as ações de confirmar, marcar como realizada, remarcar e cancelar.
 */
export default function Agenda({ semanaInicial, onNovo, onRemarcar, onProntuario }) {
  const [semana, setSemana] = useState(() => inicioDaSemana(semanaInicial ?? hojeIso()));
  const [agendamentos, setAgendamentos] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [ocupado, setOcupado] = useState(null); // id do agendamento com ação em andamento
  const [erro, setErro] = useState('');

  const fimSemana = somarDias(semana, 7); // exclusivo
  const hoje = hojeIso();

  const carregar = useCallback(
    () =>
      agendamentosApi
        .listarPorIntervalo(montarDataHora(semana, '00:00'), montarDataHora(fimSemana, '00:00'))
        .then(setAgendamentos),
    [semana, fimSemana]
  );

  useEffect(() => {
    setCarregando(true);
    setErro('');
    carregar()
      .catch((e) => setErro(e.message))
      .finally(() => setCarregando(false));
  }, [carregar]);

  async function executar(id, acao, confirmacao) {
    if (confirmacao && !window.confirm(confirmacao)) return;
    setErro('');
    setOcupado(id);
    try {
      await acao(id);
      await carregar();
    } catch (e) {
      setErro(e.message);
    } finally {
      setOcupado(null);
    }
  }

  const porDia = agruparPorDia(agendamentos);
  const dias = Object.keys(porDia);
  const ativos = agendamentos.filter((a) => a.status !== 'CANCELADA').length;

  return (
    <section className="card">
      <div className="card-topo">
        <h1>Agenda</h1>
        <button className="btn primario" onClick={onNovo}>+ Nova consulta</button>
      </div>

      <div className="navegacao-semana">
        <button className="btn" onClick={() => setSemana(somarDias(semana, -7))} aria-label="Semana anterior">
          ← Anterior
        </button>
        <div className="semana-rotulo">
          <strong>{formatarData(semana)} a {formatarData(somarDias(semana, 6))}</strong>
          <span>{ativos} {ativos === 1 ? 'consulta' : 'consultas'} na semana</span>
        </div>
        <div className="botoes-inline">
          <button className="btn" onClick={() => setSemana(inicioDaSemana(hoje))} disabled={semana === inicioDaSemana(hoje)}>
            Hoje
          </button>
          <button className="btn" onClick={() => setSemana(somarDias(semana, 7))} aria-label="Próxima semana">
            Próxima →
          </button>
        </div>
      </div>

      {erro && <div className="alerta erro" role="alert">{erro}</div>}

      {carregando ? (
        <p className="vazio">Carregando...</p>
      ) : dias.length === 0 ? (
        <p className="vazio">Nenhuma consulta agendada nesta semana.</p>
      ) : (
        dias.map((dia) => (
          <div key={dia} className={`dia-agenda${dia === hoje ? ' hoje' : ''}`}>
            <h2>
              {rotuloDia(dia)}
              {dia === hoje && <span className="selo ativo">Hoje</span>}
            </h2>
            <table className="tabela tabela-agenda">
              <thead>
                <tr>
                  <th>Horário</th>
                  <th>Paciente</th>
                  <th>Status</th>
                  <th>Observações</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {porDia[dia].map((a) => {
                  const pode = acoesPermitidas(a.status);
                  const desabilitado = ocupado === a.id;
                  return (
                    <tr key={a.id} className={`agendamento ${a.status.toLowerCase()}`}>
                      <td className="mono">{horaDe(a.dataHoraInicio)} – {horaDe(a.dataHoraFim)}</td>
                      <td>
                        <button className="link" onClick={() => onProntuario(a.pacienteId)}>
                          {a.pacienteNome}
                        </button>
                      </td>
                      <td>
                        <span className={`selo status-${a.status.toLowerCase()}`}>
                          {STATUS_AGENDAMENTO[a.status]}
                        </span>
                      </td>
                      <td className="observacoes">{a.observacoes || '—'}</td>
                      <td className="acoes">
                        {pode.confirmar && (
                          <button className="btn" disabled={desabilitado}
                            onClick={() => executar(a.id, agendamentosApi.confirmar)}>
                            Confirmar
                          </button>
                        )}{' '}
                        {pode.realizar && (
                          <button className="btn" disabled={desabilitado}
                            onClick={() => executar(a.id, agendamentosApi.realizar)}>
                            Realizada
                          </button>
                        )}{' '}
                        {pode.remarcar && (
                          <button className="btn" disabled={desabilitado} onClick={() => onRemarcar(a.id)}>
                            Remarcar
                          </button>
                        )}{' '}
                        {pode.cancelar && (
                          <button className="btn perigo" disabled={desabilitado}
                            onClick={() => executar(a.id, agendamentosApi.cancelar,
                              `Cancelar a consulta de ${a.pacienteNome} às ${horaDe(a.dataHoraInicio)}?`)}>
                            Cancelar
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        ))
      )}
    </section>
  );
}
