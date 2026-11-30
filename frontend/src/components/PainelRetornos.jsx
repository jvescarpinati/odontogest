import { useCallback, useEffect, useState } from 'react';
import { retornosApi } from '../api.js';
import { formatarData, formatarDataHora, formatarTelefone } from '../utils/formatters.js';
import { OPCOES_PERIODO, STATUS_CONTATO, textoDias, textoMeses } from '../utils/retornos.js';

/**
 * US08 - Painel de lembretes de retorno e manutenções periódicas.
 *  1. Destaque: tratamentos ortodônticos sem manutenção há mais de 30 dias.
 *  2. Pacientes sem consulta realizada há mais de N meses (filtro).
 * Em cada linha a recepção registra o resultado do contato.
 */
export default function PainelRetornos({ onProntuario, onAgendar }) {
  const [filtro, setFiltro] = useState({
    meses: 6,
    incluirNuncaConsultados: true,
    ocultarComConsultaMarcada: true,
  });
  const [pacientes, setPacientes] = useState([]);
  const [ortodonticos, setOrtodonticos] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [registrando, setRegistrando] = useState(null); // id do paciente em registro
  const [erro, setErro] = useState('');

  const carregarPacientes = useCallback(() => retornosApi.pacientes(filtro).then(setPacientes), [filtro]);

  useEffect(() => {
    setCarregando(true);
    setErro('');
    carregarPacientes()
      .catch((e) => setErro(e.message))
      .finally(() => setCarregando(false));
  }, [carregarPacientes]);

  useEffect(() => {
    retornosApi.ortodonticos(30).then(setOrtodonticos).catch((e) => setErro(e.message));
  }, []);

  // Registra o contato e atualiza o "último contato" nas duas listas sem recarregar tudo.
  async function registrar(pacienteId, status) {
    setErro('');
    setRegistrando(pacienteId);
    try {
      const contato = await retornosApi.registrarContato(pacienteId, status, null);
      const atualizar = (lista) =>
        lista.map((item) => (item.pacienteId === pacienteId ? { ...item, ultimoContato: contato } : item));
      setPacientes(atualizar);
      setOrtodonticos(atualizar);
    } catch (e) {
      setErro(e.message);
    } finally {
      setRegistrando(null);
    }
  }

  const acoes = (item) => (
    <AcoesContato
      item={item}
      ocupado={registrando === item.pacienteId}
      onRegistrar={registrar}
      onAgendar={onAgendar}
    />
  );

  return (
    <section className="card">
      <div className="card-topo">
        <h1>Retornos e manutenções</h1>
      </div>

      {erro && <div className="alerta erro" role="alert">{erro}</div>}

      {ortodonticos.length > 0 && (
        <div className="destaque-ortodontia">
          <h2>⚠ Ortodontia sem manutenção há mais de 30 dias ({ortodonticos.length})</h2>
          <table className="tabela tabela-retornos">
            <thead>
              <tr>
                <th>Paciente</th>
                <th>Tratamento</th>
                <th>Última manutenção</th>
                <th>Último contato</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {ortodonticos.map((o) => (
                <tr key={o.planoId}>
                  <td>
                    <button className="link" onClick={() => onProntuario(o.pacienteId)}>{o.pacienteNome}</button>
                    <div className="nota">{formatarTelefone(o.telefone)}</div>
                  </td>
                  <td>{o.titulo}</td>
                  <td>
                    <span className="selo atraso">{textoDias(o.diasSemManutencao)}</span>
                    <div className="nota">
                      {o.ultimaManutencao
                        ? `Última em ${formatarData(o.ultimaManutencao.slice(0, 10))}`
                        : `Nenhuma desde o início (${formatarData(o.inicioPlano.slice(0, 10))})`}
                    </div>
                    {o.proximaConsulta && (
                      <div className="nota">Próxima consulta: {formatarDataHora(o.proximaConsulta)}</div>
                    )}
                  </td>
                  <td><SeloContato contato={o.ultimoContato} /></td>
                  <td className="acoes">{acoes(o)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h2>Pacientes sem consulta realizada</h2>
      <div className="filtros">
        <label className="campo">
          <span>Última consulta há mais de</span>
          <select
            value={filtro.meses}
            onChange={(e) => setFiltro({ ...filtro, meses: Number(e.target.value) })}
          >
            {OPCOES_PERIODO.map((m) => (
              <option key={m} value={m}>{m} meses</option>
            ))}
          </select>
        </label>
        <label className="checkbox">
          <input
            type="checkbox"
            checked={filtro.incluirNuncaConsultados}
            onChange={(e) => setFiltro({ ...filtro, incluirNuncaConsultados: e.target.checked })}
          />
          Incluir quem nunca consultou
        </label>
        <label className="checkbox">
          <input
            type="checkbox"
            checked={filtro.ocultarComConsultaMarcada}
            onChange={(e) => setFiltro({ ...filtro, ocultarComConsultaMarcada: e.target.checked })}
          />
          Ocultar quem já tem consulta marcada
        </label>
      </div>

      {carregando ? (
        <p className="vazio">Carregando...</p>
      ) : pacientes.length === 0 ? (
        <p className="vazio">Nenhum paciente precisa de retorno com esse filtro.</p>
      ) : (
        <>
          <p className="nota">{pacientes.length} {pacientes.length === 1 ? 'paciente' : 'pacientes'} para contatar</p>
          <table className="tabela tabela-retornos">
            <thead>
              <tr>
                <th>Paciente</th>
                <th>Telefone</th>
                <th>Última consulta</th>
                <th>Último contato</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {pacientes.map((p) => (
                <tr key={p.pacienteId}>
                  <td>
                    <button className="link" onClick={() => onProntuario(p.pacienteId)}>{p.nome}</button>
                  </td>
                  <td className="mono">{formatarTelefone(p.telefone)}</td>
                  <td>
                    {p.ultimaConsulta ? (
                      <>
                        {formatarData(p.ultimaConsulta.slice(0, 10))}
                        <div className="nota">{textoMeses(p.mesesSemConsulta)}</div>
                      </>
                    ) : (
                      <span className="nota">Nunca consultou</span>
                    )}
                    {p.proximaConsulta && (
                      <div className="nota">Próxima: {formatarDataHora(p.proximaConsulta)}</div>
                    )}
                  </td>
                  <td><SeloContato contato={p.ultimoContato} /></td>
                  <td className="acoes">{acoes(p)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </section>
  );
}

function SeloContato({ contato }) {
  if (!contato) return <span className="nota">Sem contato</span>;
  return (
    <>
      <span className={`selo contato-${contato.status.toLowerCase()}`}>{STATUS_CONTATO[contato.status]}</span>
      <div className="nota">{formatarDataHora(contato.registradoEm)}</div>
    </>
  );
}

function AcoesContato({ item, ocupado, onRegistrar, onAgendar }) {
  return (
    <div className="acoes-contato">
      {Object.entries(STATUS_CONTATO).map(([status, rotulo]) => (
        <button
          key={status}
          className="btn"
          disabled={ocupado}
          title={`Registrar contato: ${rotulo}`}
          onClick={() => onRegistrar(item.pacienteId, status)}
        >
          {rotulo}
        </button>
      ))}
      <button className="btn primario" onClick={() => onAgendar(item.pacienteId)}>Agendar</button>
    </div>
  );
}
