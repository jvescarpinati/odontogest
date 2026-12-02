import { useCallback, useEffect, useState } from 'react';
import { pacientesApi, planosApi } from '../api.js';
import PlanoCard from './PlanoCard.jsx';
import LinhaDoTempo from './LinhaDoTempo.jsx';
import AnamneseCard from './AnamneseCard.jsx';
import ConsultasPaciente from './ConsultasPaciente.jsx';
import DocumentosPaciente from './DocumentosPaciente.jsx';
import { formatarMoeda } from '../utils/financeiro.js';

/**
 * Tela do paciente (prontuário).
 * US02: anamnese · US04: consultas · US05: planos com progresso e linha do tempo clínica
 * US07: documentos · US08: marcação de plano ortodôntico.
 */
export default function PacienteProntuario({ id, onVoltar, onAgendar }) {
  const [paciente, setPaciente] = useState(null);
  const [planos, setPlanos] = useState([]);
  const [evolucoes, setEvolucoes] = useState([]);
  const [novoPlano, setNovoPlano] = useState('');
  const [novoPlanoOrtodontico, setNovoPlanoOrtodontico] = useState(false);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState('');

  const carregar = useCallback(async () => {
    const [p, pl, ev] = await Promise.all([
      pacientesApi.buscar(id),
      planosApi.listar(id),
      pacientesApi.evolucoes(id),
    ]);
    setPaciente(p);
    setPlanos([...pl].sort((a, b) => a.id - b.id));
    setEvolucoes(ev);
  }, [id]);

  useEffect(() => {
    carregar()
      .catch((e) => setErro(e.message))
      .finally(() => setCarregando(false));
  }, [carregar]);

  // Executa uma ação na API e recarrega planos + linha do tempo.
  async function acao(fn) {
    setErro('');
    try {
      await fn();
      await carregar();
    } catch (e) {
      setErro(e.message);
      throw e;
    }
  }

  async function criarPlano(e) {
    e.preventDefault();
    if (!novoPlano.trim()) return;
    await acao(() => planosApi.criar(id, novoPlano, novoPlanoOrtodontico)).catch(() => {});
    setNovoPlano('');
    setNovoPlanoOrtodontico(false);
  }

  const totalEmAtraso = planos.reduce((soma, p) => soma + (p.financeiro?.totalEmAtraso ?? 0), 0);

  if (carregando) return <p className="vazio">Carregando...</p>;

  return (
    <section className="card">
      <div className="card-topo">
        <h1>Prontuário — {paciente?.nome}</h1>
        <button className="btn" onClick={onVoltar}>← Voltar</button>
      </div>

      {erro && <div className="alerta erro">{erro}</div>}

      {totalEmAtraso > 0 && (
        <div className="alerta erro" role="alert">
          Inadimplência: {formatarMoeda(totalEmAtraso)} em parcelas atrasadas neste paciente.
        </div>
      )}

      <AnamneseCard pacienteId={id} />

      {onAgendar && <ConsultasPaciente pacienteId={id} onAgendar={onAgendar} />}

      {paciente && <DocumentosPaciente paciente={paciente} />}

      <h2>Planos de tratamento</h2>
      {planos.length === 0 && <p className="vazio">Nenhum plano de tratamento cadastrado.</p>}
      {planos.map((plano) => (
        <PlanoCard
          key={plano.id}
          plano={plano}
          onConcluirEtapa={(planoId, etapaId, obs) =>
            acao(() => planosApi.concluirEtapa(planoId, etapaId, obs))
          }
          onAdicionarEtapa={(planoId, proc) => acao(() => planosApi.adicionarEtapa(planoId, proc))}
          onReordenarEtapas={(planoId, ids) => acao(() => planosApi.reordenarEtapas(planoId, ids))}
          onRemoverEtapa={(planoId, etapaId) => acao(() => planosApi.removerEtapa(planoId, etapaId))}
          onAlterarStatus={(planoId, status) => acao(() => planosApi.alterarStatus(planoId, status))}
          onDefinirFinanceiro={(planoId, dados) => acao(() => planosApi.definirFinanceiro(planoId, dados))}
          onDarBaixaParcela={(planoId, parcelaId, dados) =>
            acao(() => planosApi.darBaixaParcela(planoId, parcelaId, dados))
          }
        />
      ))}

      <form className="linha-form" onSubmit={criarPlano}>
        <input
          placeholder="Título do novo plano de tratamento"
          value={novoPlano}
          onChange={(e) => setNovoPlano(e.target.value)}
        />
        <label className="checkbox" title="Tratamentos ortodônticos aparecem no painel de retornos se ficarem 30 dias sem manutenção">
          <input
            type="checkbox"
            checked={novoPlanoOrtodontico}
            onChange={(e) => setNovoPlanoOrtodontico(e.target.checked)}
          />
          Ortodôntico
        </label>
        <button className="btn">+ Novo plano</button>
      </form>

      <h2>Evolução clínica</h2>
      <LinhaDoTempo evolucoes={evolucoes} />
    </section>
  );
}
