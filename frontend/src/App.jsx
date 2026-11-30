import { useState } from 'react';
import PacienteList from './components/PacienteList.jsx';
import PacienteForm from './components/PacienteForm.jsx';
import PacienteProntuario from './components/PacienteProntuario.jsx';
import Agenda from './components/Agenda.jsx';
import AgendamentoForm from './components/AgendamentoForm.jsx';
import PainelRetornos from './components/PainelRetornos.jsx';
import { dataDe } from './utils/agenda.js';

/**
 * Navegação simples por estado, sem biblioteca de rotas:
 *  { tela: 'lista' } | { tela: 'novo' } | { tela: 'editar', id } | { tela: 'prontuario', id }
 *  { tela: 'agenda', semana? } | { tela: 'agendar', pacienteId?, voltar } | { tela: 'remarcar', id, voltar }
 *  { tela: 'retornos' }
 */
export default function App() {
  const [view, setView] = useState({ tela: 'lista' });
  const [aviso, setAviso] = useState('');

  function navegar(novaView) {
    setAviso(''); // o aviso de sucesso só faz sentido na tela seguinte ao salvamento
    setView(novaView);
  }

  function aoSalvar(mensagem, proximaView = { tela: 'lista' }) {
    setView(proximaView);
    setAviso(mensagem);
  }

  // Seção ativa no menu (o formulário de agendamento pertence à seção de onde veio)
  const origem = view.voltar?.tela ?? view.tela;
  const secao = origem === 'retornos' ? 'retornos'
    : ['agenda', 'agendar', 'remarcar'].includes(origem) ? 'agenda'
    : 'pacientes';
  const itemMenu = (nome, rotulo, destino) => (
    <button
      className={secao === nome ? 'ativo' : ''}
      aria-current={secao === nome ? 'page' : undefined}
      onClick={() => navegar(destino)}
    >
      {rotulo}
    </button>
  );

  return (
    <>
      <header className="topo">
        <span className="logo">🦷 OdontoGest</span>
        <nav className="menu" aria-label="Seções">
          {itemMenu('pacientes', 'Pacientes', { tela: 'lista' })}
          {itemMenu('agenda', 'Agenda', { tela: 'agenda' })}
          {itemMenu('retornos', 'Retornos', { tela: 'retornos' })}
        </nav>
      </header>

      <main className="conteudo">
        {aviso && <div className="alerta sucesso">{aviso}</div>}

        {view.tela === 'lista' && (
          <PacienteList
            onNovo={() => navegar({ tela: 'novo' })}
            onEditar={(id) => navegar({ tela: 'editar', id })}
            onProntuario={(id) => navegar({ tela: 'prontuario', id })}
          />
        )}
        {view.tela === 'prontuario' && (
          <PacienteProntuario
            id={view.id}
            onVoltar={() => navegar({ tela: 'lista' })}
            onAgendar={(pacienteId) =>
              navegar({ tela: 'agendar', pacienteId, voltar: { tela: 'prontuario', id: view.id } })
            }
          />
        )}
        {view.tela === 'novo' && (
          <PacienteForm
            onSalvo={() => aoSalvar('Paciente cadastrado com sucesso.')}
            onCancelar={() => navegar({ tela: 'lista' })}
          />
        )}
        {view.tela === 'editar' && (
          <PacienteForm
            id={view.id}
            onSalvo={() => aoSalvar('Dados do paciente atualizados.')}
            onCancelar={() => navegar({ tela: 'lista' })}
          />
        )}

        {view.tela === 'agenda' && (
          <Agenda
            semanaInicial={view.semana}
            onNovo={() => navegar({ tela: 'agendar', voltar: { tela: 'agenda', semana: view.semana } })}
            onRemarcar={(id) => navegar({ tela: 'remarcar', id, voltar: { tela: 'agenda', semana: view.semana } })}
            onProntuario={(id) => navegar({ tela: 'prontuario', id })}
          />
        )}
        {view.tela === 'retornos' && (
          <PainelRetornos
            onProntuario={(id) => navegar({ tela: 'prontuario', id })}
            onAgendar={(pacienteId) => navegar({ tela: 'agendar', pacienteId, voltar: { tela: 'retornos' } })}
          />
        )}
        {view.tela === 'agendar' && (
          <AgendamentoForm
            pacienteIdInicial={view.pacienteId}
            onSalvo={(inicio) =>
              aoSalvar('Consulta agendada com sucesso.', { tela: 'agenda', semana: dataDe(inicio) })
            }
            onCancelar={() => navegar(view.voltar ?? { tela: 'agenda' })}
          />
        )}
        {view.tela === 'remarcar' && (
          <AgendamentoForm
            id={view.id}
            onSalvo={(inicio) =>
              aoSalvar('Consulta remarcada com sucesso.', { tela: 'agenda', semana: dataDe(inicio) })
            }
            onCancelar={() => navegar(view.voltar ?? { tela: 'agenda' })}
          />
        )}
      </main>
    </>
  );
}
