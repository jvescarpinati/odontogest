import { useEffect, useState } from 'react';
import { agendamentosApi, pacientesApi, planosApi } from '../api.js';
import { formatarCpf, hojeIso } from '../utils/formatters.js';
import { dataDe, horaDe, montarDataHora, validarAgendamento } from '../utils/agenda.js';

const VAZIO = { pacienteId: '', data: '', horaInicio: '', horaFim: '', etapaId: '', observacoes: '' };

/** Soma minutos a "HH:mm" (sem passar de 23:59). Usado para sugerir o término. */
function somarMinutos(hora, minutos) {
  const [h, m] = hora.split(':').map(Number);
  const total = Math.min(h * 60 + m + minutos, 23 * 60 + 59);
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

/**
 * US04 - Formulário de agendamento: serve para novo agendamento (sem id)
 * e para remarcar (com id). Na remarcação o paciente não pode ser trocado
 * (regra do backend). Opcionalmente vincula a consulta a uma etapa de um
 * plano de tratamento do paciente (integração com a US03).
 */
export default function AgendamentoForm({ id, pacienteIdInicial, onSalvo, onCancelar }) {
  const editando = id != null;
  const [form, setForm] = useState({ ...VAZIO, pacienteId: pacienteIdInicial ?? '' });
  const [pacientes, setPacientes] = useState([]);
  const [etapas, setEtapas] = useState([]);
  const [erros, setErros] = useState({});
  const [erroGeral, setErroGeral] = useState('');
  const [carregando, setCarregando] = useState(true);
  const [salvando, setSalvando] = useState(false);

  // Carrega pacientes (para o seletor) e, na remarcação, o agendamento atual.
  useEffect(() => {
    const tarefas = [pacientesApi.listar()];
    if (editando) tarefas.push(agendamentosApi.buscar(id));
    Promise.all(tarefas)
      .then(([lista, ag]) => {
        setPacientes(lista);
        if (ag) {
          setForm({
            pacienteId: ag.pacienteId,
            data: dataDe(ag.dataHoraInicio),
            horaInicio: horaDe(ag.dataHoraInicio),
            horaFim: horaDe(ag.dataHoraFim),
            etapaId: ag.etapaId ?? '',
            observacoes: ag.observacoes ?? '',
          });
        }
      })
      .catch((e) => setErroGeral(e.message))
      .finally(() => setCarregando(false));
  }, [id, editando]);

  // Etapas pendentes dos planos ativos do paciente escolhido (vínculo opcional).
  useEffect(() => {
    if (!form.pacienteId) {
      setEtapas([]);
      return;
    }
    planosApi
      .listar(form.pacienteId)
      .then((planos) =>
        setEtapas(
          planos
            .filter((p) => p.status === 'ATIVO')
            .flatMap((p) =>
              p.etapas
                .filter((e) => e.status !== 'CONCLUIDA')
                .map((e) => ({ id: e.id, rotulo: `${p.titulo} — ${e.ordem}. ${e.procedimento}` }))
            )
        )
      )
      .catch(() => setEtapas([])); // sem planos não impede agendar
  }, [form.pacienteId]);

  function alterar(campo, valor) {
    setForm((f) => {
      const novo = { ...f, [campo]: valor };
      if (campo === 'pacienteId') novo.etapaId = '';
      // Sugere 1 h de consulta quando o término ainda não foi escolhido.
      if (campo === 'horaInicio' && valor && !f.horaFim) novo.horaFim = somarMinutos(valor, 60);
      return novo;
    });
    setErros((e) => ({ ...e, [campo]: undefined }));
  }

  async function salvar(e) {
    e.preventDefault();
    setErroGeral('');
    const locais = validarAgendamento(form);
    setErros(locais);
    if (Object.keys(locais).length) return;

    const dados = {
      pacienteId: Number(form.pacienteId),
      dataHoraInicio: montarDataHora(form.data, form.horaInicio),
      dataHoraFim: montarDataHora(form.data, form.horaFim),
      etapaId: form.etapaId ? Number(form.etapaId) : null,
      observacoes: form.observacoes.trim() || null,
    };

    setSalvando(true);
    try {
      if (editando) await agendamentosApi.atualizar(id, dados);
      else await agendamentosApi.criar(dados);
      onSalvo(dados.dataHoraInicio);
    } catch (err) {
      // 409 = conflito de horário; 400 = validação do backend
      setErroGeral(err.message);
      if (err.status === 400) setErros(err.campos ?? {});
    } finally {
      setSalvando(false);
    }
  }

  if (carregando) return <section className="card"><p className="vazio">Carregando...</p></section>;

  return (
    <section className="card">
      <div className="card-topo">
        <h1>{editando ? 'Remarcar consulta' : 'Nova consulta'}</h1>
      </div>

      {erroGeral && <div className="alerta erro" role="alert">{erroGeral}</div>}

      <form onSubmit={salvar} noValidate className="formulario">
        <Campo label="Paciente" obrigatorio erro={erros.pacienteId} largo>
          <select
            value={form.pacienteId}
            disabled={editando}
            onChange={(e) => alterar('pacienteId', e.target.value)}
          >
            <option value="">Selecione...</option>
            {pacientes.map((p) => (
              <option key={p.id} value={p.id}>
                {p.nome} — {formatarCpf(p.cpf)}
              </option>
            ))}
          </select>
        </Campo>

        <Campo label="Data" obrigatorio erro={erros.data}>
          <input type="date" min={hojeIso()} value={form.data} onChange={(e) => alterar('data', e.target.value)} />
        </Campo>

        <div className="campo-duplo">
          <Campo label="Início" obrigatorio erro={erros.horaInicio ?? erros.dataHoraInicio}>
            <input type="time" value={form.horaInicio} onChange={(e) => alterar('horaInicio', e.target.value)} />
          </Campo>
          <Campo label="Término" obrigatorio erro={erros.horaFim ?? erros.dataHoraFim}>
            <input type="time" value={form.horaFim} onChange={(e) => alterar('horaFim', e.target.value)} />
          </Campo>
        </div>

        <Campo label="Etapa do tratamento (opcional)" largo>
          <select
            value={form.etapaId}
            disabled={!form.pacienteId || etapas.length === 0}
            onChange={(e) => alterar('etapaId', e.target.value)}
          >
            <option value="">
              {form.pacienteId && etapas.length === 0 ? 'Nenhuma etapa pendente em plano ativo' : 'Sem vínculo'}
            </option>
            {etapas.map((et) => (
              <option key={et.id} value={et.id}>{et.rotulo}</option>
            ))}
          </select>
        </Campo>

        <Campo label="Observações" largo>
          <textarea
            rows={3}
            maxLength={2000}
            value={form.observacoes}
            placeholder="Ex.: Retorno para avaliação da restauração."
            onChange={(e) => alterar('observacoes', e.target.value)}
          />
        </Campo>

        <div className="botoes largo">
          <button type="button" className="btn" onClick={onCancelar} disabled={salvando}>Cancelar</button>
          <button type="submit" className="btn primario" disabled={salvando}>
            {salvando ? 'Salvando...' : editando ? 'Salvar alterações' : 'Agendar'}
          </button>
        </div>
      </form>
    </section>
  );
}

function Campo({ label, obrigatorio, erro, largo, children }) {
  return (
    <label className={`campo ${largo ? 'largo' : ''} ${erro ? 'com-erro' : ''}`}>
      <span>{label}{obrigatorio && <em> *</em>}</span>
      {children}
      {erro && <small>{erro}</small>}
    </label>
  );
}
