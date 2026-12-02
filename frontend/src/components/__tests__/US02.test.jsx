import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor } from '@testing-library/react';
import AnamneseCard from '../AnamneseCard.jsx';
import { anamneseApi } from '../../api.js';

// A API é substituída por dublês: o teste não depende do backend.
vi.mock('../../api.js', () => ({
  anamneseApi: { buscar: vi.fn(), salvar: vi.fn() },
}));

afterEach(cleanup);
beforeEach(() => vi.resetAllMocks());

const naoEncontrada = () => Object.assign(new Error('Anamnese não encontrada'), { status: 404 });

const anamnese = {
  id: 1,
  pacienteId: 7,
  pacienteNome: 'Maria Silva',
  alergias: 'Penicilina',
  condicoesPreexistentes: 'Hipertensão',
  medicamentosEmUso: null,
  alertasGraves: 'Risco de sangramento',
  dataModificacao: '2026-11-30T10:15:00',
};

describe('AnamneseCard - exibição', () => {
  it('mostra o estado vazio quando o paciente ainda não tem anamnese (404)', async () => {
    anamneseApi.buscar.mockRejectedValue(naoEncontrada());
    render(<AnamneseCard pacienteId={7} />);

    expect(await screen.findByText('Nenhuma anamnese registrada para este paciente.')).toBeTruthy();
    expect(screen.getByText('+ Registrar anamnese')).toBeTruthy();
    expect(screen.queryByRole('alert')).toBeNull(); // 404 não é exibido como erro
  });

  it('destaca o alerta grave no topo', async () => {
    anamneseApi.buscar.mockResolvedValue(anamnese);
    render(<AnamneseCard pacienteId={7} />);

    const alerta = await screen.findByRole('alert');
    expect(alerta.textContent).toContain('Risco de sangramento');
  });

  it('exibe os campos preenchidos e marca os vazios', async () => {
    anamneseApi.buscar.mockResolvedValue(anamnese);
    render(<AnamneseCard pacienteId={7} />);

    expect(await screen.findByText('Penicilina', { selector: 'dd' })).toBeTruthy();
    expect(screen.getByText('Hipertensão')).toBeTruthy();
    expect(screen.getByText('Nada informado')).toBeTruthy(); // medicamentos em uso
    expect(screen.getByText('Última atualização: 30/11/2026 10:15')).toBeTruthy();
  });

  it('destaca as alergias no topo junto com o alerta grave', async () => {
    anamneseApi.buscar.mockResolvedValue(anamnese);
    render(<AnamneseCard pacienteId={7} />);

    const alerta = await screen.findByRole('alert');
    expect(alerta.textContent).toContain('Alergias: Penicilina');
    expect(alerta.textContent).toContain('Alerta grave: Risco de sangramento');
  });

  it('destaca as alergias mesmo sem alertas graves', async () => {
    anamneseApi.buscar.mockResolvedValue({ ...anamnese, alertasGraves: null });
    render(<AnamneseCard pacienteId={7} />);

    const alerta = await screen.findByRole('alert');
    expect(alerta.textContent).toContain('Alergias: Penicilina');
    expect(alerta.textContent).not.toContain('Alerta grave');
  });

  it('não exibe destaque quando não há alergias nem alertas graves', async () => {
    anamneseApi.buscar.mockResolvedValue({ ...anamnese, alergias: null, alertasGraves: null });
    render(<AnamneseCard pacienteId={7} />);

    await screen.findByText('Hipertensão');
    expect(screen.queryByRole('alert')).toBeNull();
  });

  it('mostra erro quando a API falha por outro motivo', async () => {
    anamneseApi.buscar.mockRejectedValue(Object.assign(new Error('Erro 500'), { status: 500 }));
    render(<AnamneseCard pacienteId={7} />);

    expect(await screen.findByText('Erro 500')).toBeTruthy();
  });
});

describe('AnamneseCard - registro e edição', () => {
  it('registra uma anamnese nova enviando apenas os campos preenchidos', async () => {
    anamneseApi.buscar.mockRejectedValue(naoEncontrada());
    anamneseApi.salvar.mockResolvedValue({ ...anamnese, alertasGraves: null });
    render(<AnamneseCard pacienteId={7} />);

    fireEvent.click(await screen.findByText('+ Registrar anamnese'));
    fireEvent.change(screen.getByLabelText('Alergias'), { target: { value: '  Penicilina ' } });
    fireEvent.click(screen.getByText('Salvar anamnese'));

    await waitFor(() =>
      expect(anamneseApi.salvar).toHaveBeenCalledWith(7, {
        alergias: 'Penicilina',
        condicoesPreexistentes: null,
        medicamentosEmUso: null,
        alertasGraves: null,
      })
    );
    expect(await screen.findByText('Penicilina', { selector: 'dd' })).toBeTruthy(); // voltou ao modo de exibição
  });

  it('não envia uma anamnese totalmente em branco', async () => {
    anamneseApi.buscar.mockRejectedValue(naoEncontrada());
    render(<AnamneseCard pacienteId={7} />);

    fireEvent.click(await screen.findByText('+ Registrar anamnese'));
    fireEvent.click(screen.getByText('Salvar anamnese'));

    expect(await screen.findByText('Preencha ao menos um campo da anamnese.')).toBeTruthy();
    expect(anamneseApi.salvar).not.toHaveBeenCalled();
  });

  it('abre a edição com os dados atuais', async () => {
    anamneseApi.buscar.mockResolvedValue(anamnese);
    render(<AnamneseCard pacienteId={7} />);

    fireEvent.click(await screen.findByText('Editar anamnese'));
    expect(screen.getByLabelText('Alergias').value).toBe('Penicilina');
    expect(screen.getByLabelText('Alertas graves').value).toBe('Risco de sangramento');
    expect(screen.getByLabelText('Medicamentos em uso').value).toBe('');
  });
});
