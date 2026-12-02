import { useEffect, useState } from 'react';
import { anamneseApi } from '../api.js';
import { formatarDataHora } from '../utils/formatters.js';

const CAMPOS = [
  { nome: 'alergias', rotulo: 'Alergias', exemplo: 'Ex.: Penicilina, látex, dipirona. Deixe em branco se não houver.' },
  { nome: 'condicoesPreexistentes', rotulo: 'Condições preexistentes', exemplo: 'Ex.: Hipertensão, diabetes tipo 2.' },
  { nome: 'medicamentosEmUso', rotulo: 'Medicamentos em uso', exemplo: 'Ex.: Losartana 50 mg (1x ao dia).' },
  { nome: 'alertasGraves', rotulo: 'Alertas graves', exemplo: 'Ex.: Risco de sangramento, usa anticoagulante.' },
];

const VAZIO = { alergias: '', condicoesPreexistentes: '', medicamentosEmUso: '', alertasGraves: '' };

/**
 * US02 - Anamnese e histórico clínico do paciente (uma por paciente).
 * Alergias e alertas graves ficam destacados no topo para serem vistos antes do atendimento.
 */
export default function AnamneseCard({ pacienteId }) {
  const [anamnese, setAnamnese] = useState(null); // null = ainda não registrada
  const [form, setForm] = useState(VAZIO);
  const [editando, setEditando] = useState(false);
  const [carregando, setCarregando] = useState(true);
  const [salvando, setSalvando] = useState(false);
  const [erro, setErro] = useState('');

  useEffect(() => {
    let cancelado = false;
    anamneseApi
      .buscar(pacienteId)
      .then((a) => !cancelado && setAnamnese(a))
      .catch((e) => {
        // 404 = paciente ainda sem anamnese: não é erro, é o estado inicial.
        if (!cancelado && e.status !== 404) setErro(e.message);
      })
      .finally(() => !cancelado && setCarregando(false));
    return () => {
      cancelado = true;
    };
  }, [pacienteId]);

  function iniciarEdicao() {
    setForm(
      anamnese
        ? Object.fromEntries(CAMPOS.map(({ nome }) => [nome, anamnese[nome] ?? '']))
        : VAZIO
    );
    setErro('');
    setEditando(true);
  }

  async function salvar(e) {
    e.preventDefault();
    setErro('');
    const dados = Object.fromEntries(
      CAMPOS.map(({ nome }) => [nome, form[nome].trim() || null])
    );
    if (Object.values(dados).every((v) => v === null)) {
      setErro('Preencha ao menos um campo da anamnese.');
      return;
    }
    setSalvando(true);
    try {
      setAnamnese(await anamneseApi.salvar(pacienteId, dados));
      setEditando(false);
    } catch (err) {
      setErro(err.message);
    } finally {
      setSalvando(false);
    }
  }

  if (carregando) return <p className="vazio">Carregando anamnese...</p>;

  return (
    <section className="anamnese">
      {(anamnese?.alertasGraves || anamnese?.alergias) && !editando && (
        <div className="alerta erro alerta-grave" role="alert">
          {anamnese.alertasGraves && (
            <div><strong>⚠ Alerta grave:</strong> {anamnese.alertasGraves}</div>
          )}
          {anamnese.alergias && (
            <div><strong>⚠ Alergias:</strong> {anamnese.alergias}</div>
          )}
        </div>
      )}

      <div className="secao-topo">
        <h2>Anamnese</h2>
        {!editando && (
          <button className="btn" onClick={iniciarEdicao}>
            {anamnese ? 'Editar anamnese' : '+ Registrar anamnese'}
          </button>
        )}
      </div>

      {erro && <div className="alerta erro">{erro}</div>}

      {editando ? (
        <form className="formulario" onSubmit={salvar} noValidate>
          {CAMPOS.map(({ nome, rotulo, exemplo }) => (
            <label key={nome} className="campo">
              <span>{rotulo}</span>
              <textarea
                rows={3}
                maxLength={2000}
                value={form[nome]}
                placeholder={exemplo}
                onChange={(e) => setForm({ ...form, [nome]: e.target.value })}
              />
            </label>
          ))}
          <div className="botoes largo">
            <button type="button" className="btn" onClick={() => setEditando(false)} disabled={salvando}>
              Cancelar
            </button>
            <button type="submit" className="btn primario" disabled={salvando}>
              {salvando ? 'Salvando...' : 'Salvar anamnese'}
            </button>
          </div>
        </form>
      ) : anamnese ? (
        <>
          <dl className="ficha-clinica">
            {CAMPOS.filter(({ nome }) => nome !== 'alertasGraves').map(({ nome, rotulo }) => (
              <div key={nome}>
                <dt>{rotulo}</dt>
                <dd className={anamnese[nome] ? '' : 'sem-texto'}>{anamnese[nome] || 'Nada informado'}</dd>
              </div>
            ))}
          </dl>
          <p className="nota">Última atualização: {formatarDataHora(anamnese.dataModificacao)}</p>
        </>
      ) : (
        <p className="vazio">Nenhuma anamnese registrada para este paciente.</p>
      )}
    </section>
  );
}
