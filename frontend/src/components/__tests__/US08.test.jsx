import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor, within } from '@testing-library/react';
import PainelRetornos from '../PainelRetornos.jsx';
import { retornosApi } from '../../api.js';
import { textoDias, textoMeses } from '../../utils/retornos.js';

vi.mock('../../api.js', () => ({
  retornosApi: { pacientes: vi.fn(), ortodonticos: vi.fn(), registrarContato: vi.fn() },
}));

afterEach(cleanup);
beforeEach(() => vi.resetAllMocks());

const pacientes = [
  { pacienteId: 1, nome: 'Carla', telefone: '34999990001', ultimaConsulta: null, mesesSemConsulta: null,
    proximaConsulta: null, ultimoContato: null },
  { pacienteId: 2, nome: 'Diego', telefone: '34999990002', ultimaConsulta: '2026-01-15T09:00:00', mesesSemConsulta: 10,
    proximaConsulta: null, ultimoContato: { status: 'NAO_ATENDEU', registradoEm: '2026-11-29T10:00:00' } },
];

const ortodonticos = [
  { planoId: 9, titulo: 'Aparelho fixo', pacienteId: 3, pacienteNome: 'Helena', telefone: '34988887777',
    ultimaManutencao: null, inicioPlano: '2026-09-01T10:00:00', diasSemManutencao: 90,
    proximaConsulta: null, ultimoContato: null },
];

const props = () => ({ onProntuario: vi.fn(), onAgendar: vi.fn() });

describe('utils/retornos', () => {
  it.each([
    [0, 'há menos de 1 mês'],
    [1, 'há 1 mês'],
    [8, 'há 8 meses'],
  ])('textoMeses(%i)', (meses, esperado) => {
    expect(textoMeses(meses)).toBe(esperado);
  });

  it('textoDias', () => {
    expect(textoDias(1)).toBe('1 dia sem manutenção');
    expect(textoDias(40)).toBe('40 dias sem manutenção');
  });
});

describe('PainelRetornos', () => {
  it('carrega com o filtro padrão de 6 meses', async () => {
    retornosApi.pacientes.mockResolvedValue(pacientes);
    retornosApi.ortodonticos.mockResolvedValue([]);
    render(<PainelRetornos {...props()} />);

    expect(await screen.findByText('Diego')).toBeTruthy();
    expect(retornosApi.pacientes).toHaveBeenCalledWith({
      meses: 6, incluirNuncaConsultados: true, ocultarComConsultaMarcada: true,
    });
    expect(retornosApi.ortodonticos).toHaveBeenCalledWith(30);
    expect(screen.getByText('2 pacientes para contatar')).toBeTruthy();
  });

  it('mostra tempo desde a última consulta e quem nunca consultou', async () => {
    retornosApi.pacientes.mockResolvedValue(pacientes);
    retornosApi.ortodonticos.mockResolvedValue([]);
    render(<PainelRetornos {...props()} />);

    await screen.findByText('Diego');
    expect(screen.getByText('15/01/2026')).toBeTruthy();
    expect(screen.getByText('há 10 meses')).toBeTruthy();
    expect(screen.getByText('Nunca consultou')).toBeTruthy();
    const selo = screen.getByText('Diego').closest('tr').querySelector('.selo');
    expect(selo.textContent).toBe('Não atendeu'); // selo do último contato
  });

  it('refaz a busca ao mudar os filtros', async () => {
    retornosApi.pacientes.mockResolvedValue([]);
    retornosApi.ortodonticos.mockResolvedValue([]);
    render(<PainelRetornos {...props()} />);
    await screen.findByText('Nenhum paciente precisa de retorno com esse filtro.');

    fireEvent.change(screen.getByLabelText('Última consulta há mais de'), { target: { value: '12' } });
    await waitFor(() =>
      expect(retornosApi.pacientes).toHaveBeenLastCalledWith(expect.objectContaining({ meses: 12 }))
    );

    fireEvent.click(screen.getByLabelText('Incluir quem nunca consultou'));
    await waitFor(() =>
      expect(retornosApi.pacientes).toHaveBeenLastCalledWith(
        expect.objectContaining({ meses: 12, incluirNuncaConsultados: false })
      )
    );

    fireEvent.click(screen.getByLabelText('Ocultar quem já tem consulta marcada'));
    await waitFor(() =>
      expect(retornosApi.pacientes).toHaveBeenLastCalledWith(
        expect.objectContaining({ ocultarComConsultaMarcada: false })
      )
    );
  });

  it('destaca tratamentos ortodônticos sem manutenção', async () => {
    retornosApi.pacientes.mockResolvedValue([]);
    retornosApi.ortodonticos.mockResolvedValue(ortodonticos);
    render(<PainelRetornos {...props()} />);

    expect(await screen.findByText('⚠ Ortodontia sem manutenção há mais de 30 dias (1)')).toBeTruthy();
    expect(screen.getByText('Helena')).toBeTruthy();
    expect(screen.getByText('90 dias sem manutenção')).toBeTruthy();
    expect(screen.getByText('Nenhuma desde o início (01/09/2026)')).toBeTruthy();
  });

  it('não mostra o destaque quando nenhum tratamento está atrasado', async () => {
    retornosApi.pacientes.mockResolvedValue(pacientes);
    retornosApi.ortodonticos.mockResolvedValue([]);
    render(<PainelRetornos {...props()} />);

    await screen.findByText('Diego');
    expect(screen.queryByText(/Ortodontia sem manutenção/)).toBeNull();
  });

  it('registra o status do contato e atualiza o último contato na linha', async () => {
    retornosApi.pacientes.mockResolvedValue(pacientes);
    retornosApi.ortodonticos.mockResolvedValue([]);
    retornosApi.registrarContato.mockResolvedValue({
      id: 50, pacienteId: 1, status: 'AGENDADO', observacao: null, registradoEm: '2026-11-30T16:40:00',
    });
    render(<PainelRetornos {...props()} />);

    const linha = (await screen.findByText('Carla')).closest('tr');
    expect(within(linha).getByText('Sem contato')).toBeTruthy();

    fireEvent.click(within(linha).getByTitle('Registrar contato: Agendado'));

    await waitFor(() => expect(retornosApi.registrarContato).toHaveBeenCalledWith(1, 'AGENDADO', null));
    expect(await within(linha).findByText('30/11/2026 16:40')).toBeTruthy();
    expect(within(linha).queryByText('Sem contato')).toBeNull();
  });

  it('leva para o agendamento e para o prontuário do paciente', async () => {
    retornosApi.pacientes.mockResolvedValue(pacientes);
    retornosApi.ortodonticos.mockResolvedValue([]);
    const p = props();
    render(<PainelRetornos {...p} />);

    const linha = (await screen.findByText('Diego')).closest('tr');
    fireEvent.click(within(linha).getByText('Agendar'));
    expect(p.onAgendar).toHaveBeenCalledWith(2);

    fireEvent.click(within(linha).getByText('Diego'));
    expect(p.onProntuario).toHaveBeenCalledWith(2);
  });

  it('exibe a mensagem de erro da API', async () => {
    retornosApi.pacientes.mockRejectedValue(new Error('Não foi possível conectar ao servidor.'));
    retornosApi.ortodonticos.mockResolvedValue([]);
    render(<PainelRetornos {...props()} />);

    expect(await screen.findByText('Não foi possível conectar ao servidor.')).toBeTruthy();
  });
});
