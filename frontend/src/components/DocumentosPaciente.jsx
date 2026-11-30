import { useEffect, useState } from 'react';
import { agendamentosApi, documentosApi } from '../api.js';
import { formatarCpf, formatarDataHora } from '../utils/formatters.js';
import { STATUS_AGENDAMENTO } from '../utils/agenda.js';

/**
 * US07 - Emissão de receitas, atestados e orientações pós-operatórias.
 * O texto vem do modelo já preenchido com os dados do paciente e da consulta;
 * o dentista revisa/edita e emite. O PDF é gerado pelo backend e aberto
 * numa nova aba, pronto para imprimir.
 */
export default function DocumentosPaciente({ paciente }) {
  const [documentos, setDocumentos] = useState([]);
  const [modelos, setModelos] = useState([]);
  const [consultas, setConsultas] = useState([]);
  const [emitindo, setEmitindo] = useState(false); // formulário aberto
  const [form, setForm] = useState({ modelo: '', agendamentoId: '' });
  const [texto, setTexto] = useState('');
  const [responsavel, setResponsavel] = useState(null);
  const [carregandoTexto, setCarregandoTexto] = useState(false);
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState('');

  useEffect(() => {
    documentosApi
      .listarPorPaciente(paciente.id)
      .then(setDocumentos)
      .catch((e) => setErro(e.message));
  }, [paciente.id]);

  async function abrirFormulario() {
    setErro('');
    try {
      const [listaModelos, listaConsultas] = await Promise.all([
        modelos.length ? modelos : documentosApi.modelos(),
        agendamentosApi.listarPorPaciente(paciente.id),
      ]);
      setModelos(listaModelos);
      // Mais recentes primeiro; consultas canceladas não geram documento.
      setConsultas(listaConsultas.filter((c) => c.status !== 'CANCELADA').reverse());
      setForm({ modelo: listaModelos[0]?.codigo ?? '', agendamentoId: '' });
      setEmitindo(true);
    } catch (e) {
      setErro(e.message);
    }
  }

  // Recarrega o texto preenchido sempre que o modelo ou a consulta mudam.
  useEffect(() => {
    if (!emitindo || !form.modelo) return;
    let cancelado = false;
    setCarregandoTexto(true);
    documentosApi
      .previa(paciente.id, form.modelo, form.agendamentoId || null)
      .then((p) => {
        if (cancelado) return;
        setTexto(p.texto);
        setResponsavel({ nome: p.dentistaNome, cro: p.dentistaCro });
      })
      .catch((e) => !cancelado && setErro(e.message))
      .finally(() => !cancelado && setCarregandoTexto(false));
    return () => {
      cancelado = true;
    };
  }, [emitindo, form.modelo, form.agendamentoId, paciente.id]);

  async function emitir(e) {
    e.preventDefault();
    setErro('');
    if (!texto.trim()) {
      setErro('O texto do documento não pode ficar em branco.');
      return;
    }
    // Abre a aba já no clique (senão o navegador bloqueia como pop-up) e
    // só depois aponta para o PDF.
    const aba = window.open('', '_blank');
    setSalvando(true);
    try {
      const doc = await documentosApi.emitir({
        pacienteId: paciente.id,
        modelo: form.modelo,
        agendamentoId: form.agendamentoId ? Number(form.agendamentoId) : null,
        texto,
      });
      setDocumentos((lista) => [doc, ...lista]);
      setEmitindo(false);
      if (aba) aba.location.href = documentosApi.urlPdf(doc.id);
    } catch (err) {
      aba?.close();
      setErro(err.message);
    } finally {
      setSalvando(false);
    }
  }

  const modeloAtual = modelos.find((m) => m.codigo === form.modelo);

  return (
    <section>
      <div className="secao-topo">
        <h2>Documentos</h2>
        {!emitindo && (
          <button className="btn" onClick={abrirFormulario}>+ Emitir documento</button>
        )}
      </div>

      {erro && <div className="alerta erro">{erro}</div>}

      {emitindo && (
        <form className="documento-form" onSubmit={emitir} noValidate>
          <div className="formulario">
            <label className="campo">
              <span>Modelo</span>
              <select value={form.modelo} onChange={(e) => setForm({ ...form, modelo: e.target.value })}>
                {modelos.map((m) => (
                  <option key={m.codigo} value={m.codigo}>{m.nome}</option>
                ))}
              </select>
            </label>
            <label className="campo">
              <span>Consulta (opcional)</span>
              <select
                value={form.agendamentoId}
                onChange={(e) => setForm({ ...form, agendamentoId: e.target.value })}
              >
                <option value="">Sem vínculo com consulta</option>
                {consultas.map((c) => (
                  <option key={c.id} value={c.id}>
                    {formatarDataHora(c.dataHoraInicio)} · {STATUS_AGENDAMENTO[c.status]}
                  </option>
                ))}
              </select>
            </label>
          </div>

          {/* Dados preenchidos automaticamente (vêm do cadastro e da configuração do consultório) */}
          <dl className="ficha-clinica dados-documento">
            <div>
              <dt>Paciente</dt>
              <dd>{paciente.nome} · CPF {formatarCpf(paciente.cpf)}</dd>
            </div>
            <div>
              <dt>Responsável</dt>
              <dd>{responsavel ? `${responsavel.nome} · ${responsavel.cro}` : '...'}</dd>
            </div>
          </dl>

          {modeloAtual?.vias > 1 && (
            <p className="nota">Este modelo é impresso em {modeloAtual.vias} vias (farmácia e paciente).</p>
          )}

          <label className="campo">
            <span>Texto do documento</span>
            <textarea
              className="texto-documento"
              rows={10}
              maxLength={5000}
              value={carregandoTexto ? 'Carregando modelo...' : texto}
              disabled={carregandoTexto}
              onChange={(e) => setTexto(e.target.value)}
            />
            <small className="nota">
              Revise e complete o texto. Trocar o modelo ou a consulta recarrega o texto padrão.
            </small>
          </label>

          <div className="botoes">
            <button type="button" className="btn" onClick={() => setEmitindo(false)} disabled={salvando}>
              Cancelar
            </button>
            <button type="submit" className="btn primario" disabled={salvando || carregandoTexto}>
              {salvando ? 'Gerando...' : 'Emitir e abrir PDF'}
            </button>
          </div>
        </form>
      )}

      {documentos.length === 0 ? (
        !emitindo && <p className="vazio">Nenhum documento emitido para este paciente.</p>
      ) : (
        <ul className="lista-documentos">
          {documentos.map((d) => (
            <li key={d.id}>
              <span className="mono">{formatarDataHora(d.emitidoEm)}</span>
              <strong>{d.modeloNome}</strong>
              {d.consultaInicio && <span className="nota">consulta de {formatarDataHora(d.consultaInicio)}</span>}
              <a className="btn" href={documentosApi.urlPdf(d.id)} target="_blank" rel="noreferrer">
                Abrir PDF
              </a>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
