import { useState } from 'react';
import BarraProgresso from './BarraProgresso.jsx';
import FinanceiroPlano from './FinanceiroPlano.jsx';
import { formatarDataHora } from '../utils/formatters.js';

const ROTULO_STATUS = {
  EM_ELABORACAO: 'Em elaboração',
  ATIVO: 'Ativo',
  CONCLUIDO: 'Concluído',
  PENDENTE: 'Pendente',
  EM_ANDAMENTO: 'Em andamento',
  CONCLUIDA: 'Concluída',
};

/**
 * Card de um plano de tratamento na tela do paciente.
 * US05: barra de progresso, conclusão de etapa com observações
 * e sugestão de conclusão do plano quando todas as etapas terminam.
 * (Criar etapas e ativar o plano são ações da US03, mantidas aqui só
 * para que a tela possa ser usada de ponta a ponta.)
 */
export default function PlanoCard({
  plano,
  onConcluirEtapa,
  onAdicionarEtapa,
  onAlterarStatus,
  onDefinirFinanceiro,
  onDarBaixaParcela,
}) {
  const [etapaEmConclusao, setEtapaEmConclusao] = useState(null);
  const [observacoes, setObservacoes] = useState('');
  const [novaEtapa, setNovaEtapa] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function executar(acao) {
    setEnviando(true);
    try {
      await acao();
      return true;
    } catch {
      return false; // a mensagem de erro é exibida pela tela do prontuário
    } finally {
      setEnviando(false);
    }
  }

  async function confirmarConclusao(e) {
    e.preventDefault();
    const ok = await executar(() => onConcluirEtapa(plano.id, etapaEmConclusao, observacoes));
    if (ok) {
      setEtapaEmConclusao(null);
      setObservacoes('');
    }
  }

  async function adicionarEtapa(e) {
    e.preventDefault();
    if (!novaEtapa.trim()) return;
    const ok = await executar(() => onAdicionarEtapa(plano.id, novaEtapa));
    if (ok) setNovaEtapa('');
  }

  const emElaboracao = plano.status === 'EM_ELABORACAO';
  const ativo = plano.status === 'ATIVO';

  return (
    <article className="plano">
      <div className="plano-topo">
        <h3>{plano.titulo}</h3>
        <span className="selos">
          {plano.ortodontico && <span className="selo ortodontico">Ortodôntico</span>}
          <span className={`selo ${plano.status.toLowerCase()}`}>{ROTULO_STATUS[plano.status]}</span>
        </span>
      </div>

      <BarraProgresso progresso={plano.progresso} />

      {plano.progresso?.sugerirConclusao && (
        <div className="alerta sugestao" role="status">
          <span>Todas as etapas foram finalizadas. Deseja concluir este plano de tratamento?</span>
          <button
            className="btn primario"
            disabled={enviando}
            onClick={() => executar(() => onAlterarStatus(plano.id, 'CONCLUIDO'))}
          >
            Concluir plano
          </button>
        </div>
      )}

      <ul className="etapas">
        {plano.etapas.map((etapa) => (
          <li key={etapa.id} className={`etapa ${etapa.status.toLowerCase()}`}>
            <div className="etapa-linha">
              <span className="etapa-ordem">{etapa.ordem}.</span>
              <span className="etapa-nome">{etapa.procedimento}</span>
              <span className="etapa-status">
                {etapa.status === 'CONCLUIDA'
                  ? `✔ Concluída em ${formatarDataHora(etapa.concluidaEm)}`
                  : ROTULO_STATUS[etapa.status]}
              </span>
              {ativo && etapa.status !== 'CONCLUIDA' && etapaEmConclusao !== etapa.id && (
                <button
                  className="btn"
                  onClick={() => {
                    setEtapaEmConclusao(etapa.id);
                    setObservacoes('');
                  }}
                >
                  Concluir etapa
                </button>
              )}
            </div>

            {etapaEmConclusao === etapa.id && (
              <form className="conclusao" onSubmit={confirmarConclusao}>
                <label className="campo">
                  Observações do atendimento (evolução clínica)
                  <textarea
                    rows={3}
                    maxLength={2000}
                    value={observacoes}
                    onChange={(e) => setObservacoes(e.target.value)}
                    placeholder="Ex.: Restauração em resina no dente 36, paciente sem queixas de dor."
                    autoFocus
                  />
                </label>
                <div className="botoes">
                  <button type="button" className="btn" onClick={() => setEtapaEmConclusao(null)}>
                    Cancelar
                  </button>
                  <button type="submit" className="btn primario" disabled={enviando}>
                    Confirmar conclusão
                  </button>
                </div>
              </form>
            )}
          </li>
        ))}
      </ul>

      <FinanceiroPlano
        plano={plano}
        onDefinir={onDefinirFinanceiro}
        onDarBaixa={onDarBaixaParcela}
      />

      {emElaboracao && (
        <div className="plano-elaboracao">
          <form className="linha-form" onSubmit={adicionarEtapa}>
            <input
              placeholder="Nova etapa (procedimento)"
              value={novaEtapa}
              onChange={(e) => setNovaEtapa(e.target.value)}
            />
            <button className="btn" disabled={enviando}>Adicionar etapa</button>
          </form>
          <button
            className="btn primario"
            disabled={enviando || plano.etapas.length === 0}
            onClick={() => executar(() => onAlterarStatus(plano.id, 'ATIVO'))}
          >
            Ativar plano
          </button>
        </div>
      )}
    </article>
  );
}
