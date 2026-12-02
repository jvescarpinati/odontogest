import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor } from '@testing-library/react';
import PlanoCard from '../PlanoCard.jsx';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

const etapa = (id, ordem, procedimento, status = 'PENDENTE') => ({
  id, ordem, procedimento, status, concluidaEm: null,
});

const plano = (dados = {}) => ({
  id: 7,
  titulo: 'Implante',
  status: 'EM_ELABORACAO',
  criadoEm: '2026-11-23T09:30:00',
  progresso: { etapasConcluidas: 0, totalEtapas: 3, percentual: 0, sugerirConclusao: false },
  etapas: [etapa(10, 1, 'Avaliação'), etapa(20, 2, 'Cirurgia'), etapa(30, 3, 'Prótese')],
  ...dados,
});

const botao = (nome) => screen.getByRole('button', { name: nome });

describe('PlanoCard - organização das etapas', () => {
  let onReordenarEtapas;
  let onRemoverEtapa;

  beforeEach(() => {
    onReordenarEtapas = vi.fn().mockResolvedValue();
    onRemoverEtapa = vi.fn().mockResolvedValue();
  });

  const renderizar = (dados) =>
    render(
      <PlanoCard
        plano={plano(dados)}
        onReordenarEtapas={onReordenarEtapas}
        onRemoverEtapa={onRemoverEtapa}
      />
    );

  it('mostra a data de criação do plano', () => {
    renderizar();
    expect(screen.getByText('Criado em 23/11/2026 09:30')).toBeTruthy();
  });

  it('move uma etapa para cima enviando a nova ordem completa', async () => {
    renderizar();
    fireEvent.click(botao('Mover Prótese para cima'));
    await waitFor(() => expect(onReordenarEtapas).toHaveBeenCalledWith(7, [10, 30, 20]));
  });

  it('move uma etapa para baixo enviando a nova ordem completa', async () => {
    renderizar();
    fireEvent.click(botao('Mover Avaliação para baixo'));
    await waitFor(() => expect(onReordenarEtapas).toHaveBeenCalledWith(7, [20, 10, 30]));
  });

  it('não deixa mover a primeira para cima nem a última para baixo', () => {
    renderizar();
    expect(botao('Mover Avaliação para cima').disabled).toBe(true);
    expect(botao('Mover Prótese para baixo').disabled).toBe(true);
  });

  it('remove a etapa depois da confirmação', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true);
    renderizar();
    fireEvent.click(botao('Remover Cirurgia'));
    await waitFor(() => expect(onRemoverEtapa).toHaveBeenCalledWith(7, 20));
  });

  it('mantém a etapa quando a remoção não é confirmada', () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false);
    renderizar();
    fireEvent.click(botao('Remover Cirurgia'));
    expect(onRemoverEtapa).not.toHaveBeenCalled();
  });

  it('não oferece a remoção de uma etapa concluída', () => {
    renderizar({ etapas: [etapa(10, 1, 'Avaliação', 'CONCLUIDA'), etapa(20, 2, 'Cirurgia')] });
    expect(screen.queryByRole('button', { name: 'Remover Avaliação' })).toBeNull();
    expect(botao('Remover Cirurgia')).toBeTruthy();
  });

  it('só permite reordenar e remover com o plano em elaboração', () => {
    renderizar({ status: 'ATIVO' });
    expect(screen.queryByRole('button', { name: /^Mover / })).toBeNull();
    expect(screen.queryByRole('button', { name: /^Remover / })).toBeNull();
  });
});
