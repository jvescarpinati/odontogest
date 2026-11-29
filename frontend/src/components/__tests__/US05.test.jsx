import { describe, it, expect, vi, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor } from '@testing-library/react';
import BarraProgresso from '../BarraProgresso.jsx';
import LinhaDoTempo from '../LinhaDoTempo.jsx';
import PlanoCard from '../PlanoCard.jsx';

afterEach(cleanup);

const progresso = (etapasConcluidas, totalEtapas, percentual, sugerirConclusao = false) => ({
  etapasConcluidas, totalEtapas, percentual, sugerirConclusao,
});

describe('BarraProgresso', () => {
  it.each([
    [0, 4, 0],
    [1, 4, 25],
    [2, 3, 67],
    [4, 4, 100],
  ])('exibe %i de %i etapas como %i%%', (concluidas, total, pct) => {
    render(<BarraProgresso progresso={progresso(concluidas, total, pct)} />);

    const barra = screen.getByRole('progressbar');
    expect(barra.getAttribute('aria-valuenow')).toBe(String(pct));
    expect(barra.firstChild.style.width).toBe(`${pct}%`);
    expect(screen.getByText(`${concluidas} de ${total} etapas concluídas (${pct}%)`)).toBeTruthy();
  });

  it('informa quando o plano não tem etapas', () => {
    render(<BarraProgresso progresso={progresso(0, 0, 0)} />);
    expect(screen.getByText('Nenhuma etapa cadastrada')).toBeTruthy();
  });

  it('marca a barra como completa em 100%', () => {
    render(<BarraProgresso progresso={progresso(2, 2, 100)} />);
    expect(screen.getByRole('progressbar').firstChild.className).toContain('completo');
  });
});

describe('LinhaDoTempo', () => {
  it('lista as evoluções em ordem cronológica', () => {
    render(
      <LinhaDoTempo
        evolucoes={[
          { id: 2, procedimento: 'Restauração', planoTitulo: 'Plano A', texto: 'Resina no 36', registradaEm: '2026-11-20T10:00:00' },
          { id: 1, procedimento: 'Avaliação', planoTitulo: 'Plano A', texto: null, registradaEm: '2026-11-10T09:30:00' },
        ]}
      />
    );

    const itens = screen.getAllByRole('listitem');
    expect(itens[0].textContent).toContain('Avaliação');
    expect(itens[0].textContent).toContain('10/11/2026 09:30');
    expect(itens[0].textContent).toContain('Etapa concluída sem observações.');
    expect(itens[1].textContent).toContain('Restauração');
    expect(itens[1].textContent).toContain('Resina no 36');
  });

  it('mostra mensagem quando não há evoluções', () => {
    render(<LinhaDoTempo evolucoes={[]} />);
    expect(screen.getByText('Nenhuma evolução clínica registrada ainda.')).toBeTruthy();
  });
});

describe('PlanoCard', () => {
  const planoAtivo = (sugerir = false) => ({
    id: 7,
    titulo: 'Reabilitação',
    status: 'ATIVO',
    progresso: sugerir ? progresso(2, 2, 100, true) : progresso(1, 2, 50),
    etapas: [
      { id: 1, ordem: 1, procedimento: 'Avaliação', status: 'CONCLUIDA', concluidaEm: '2026-11-10T09:30:00' },
      { id: 2, ordem: 2, procedimento: 'Restauração', status: sugerir ? 'CONCLUIDA' : 'PENDENTE', concluidaEm: null },
    ],
  });

  it('conclui uma etapa enviando as observações digitadas', async () => {
    const onConcluirEtapa = vi.fn().mockResolvedValue();
    render(<PlanoCard plano={planoAtivo()} onConcluirEtapa={onConcluirEtapa} />);

    // só a etapa pendente oferece o botão
    const botoes = screen.getAllByRole('button', { name: 'Concluir etapa' });
    expect(botoes).toHaveLength(1);
    fireEvent.click(botoes[0]);

    fireEvent.change(screen.getByLabelText(/Observações do atendimento/), {
      target: { value: 'Resina no 36, sem dor.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar conclusão' }));

    await waitFor(() =>
      expect(onConcluirEtapa).toHaveBeenCalledWith(7, 2, 'Resina no 36, sem dor.')
    );
    await waitFor(() => expect(screen.queryByLabelText(/Observações do atendimento/)).toBeNull());
  });

  it('sugere concluir o plano quando todas as etapas foram finalizadas', async () => {
    const onAlterarStatus = vi.fn().mockResolvedValue();
    render(<PlanoCard plano={planoAtivo(true)} onAlterarStatus={onAlterarStatus} />);

    expect(screen.getByRole('status').textContent).toContain('Todas as etapas foram finalizadas');
    fireEvent.click(screen.getByRole('button', { name: 'Concluir plano' }));

    await waitFor(() => expect(onAlterarStatus).toHaveBeenCalledWith(7, 'CONCLUIDO'));
  });

  it('não mostra a sugestão com etapas pendentes', () => {
    render(<PlanoCard plano={planoAtivo(false)} />);
    expect(screen.queryByRole('status')).toBeNull();
  });

  it('não permite concluir etapas de plano em elaboração', () => {
    render(<PlanoCard plano={{ ...planoAtivo(), status: 'EM_ELABORACAO' }} />);
    expect(screen.queryByRole('button', { name: 'Concluir etapa' })).toBeNull();
  });
});
