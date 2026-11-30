import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor, within } from '@testing-library/react';
import Agenda from '../Agenda.jsx';
import AgendamentoForm from '../AgendamentoForm.jsx';
import { agendamentosApi, pacientesApi, planosApi } from '../../api.js';
import {
  acoesPermitidas,
  agruparPorDia,
  inicioDaSemana,
  montarDataHora,
  rotuloDia,
  somarDias,
  validarAgendamento,
} from '../../utils/agenda.js';

vi.mock('../../api.js', () => ({
  agendamentosApi: {
    listarPorIntervalo: vi.fn(),
    buscar: vi.fn(),
    criar: vi.fn(),
    atualizar: vi.fn(),
    confirmar: vi.fn(),
    realizar: vi.fn(),
    cancelar: vi.fn(),
  },
  pacientesApi: { listar: vi.fn() },
  planosApi: { listar: vi.fn() },
}));

afterEach(cleanup);
beforeEach(() => vi.resetAllMocks());

// ---------- utilitários ----------

describe('utils/agenda', () => {
  it('calcula a segunda-feira da semana (inclusive quando a data é domingo)', () => {
    expect(inicioDaSemana('2026-12-02')).toBe('2026-11-30'); // quarta -> segunda
    expect(inicioDaSemana('2026-11-30')).toBe('2026-11-30'); // segunda
    expect(inicioDaSemana('2026-12-06')).toBe('2026-11-30'); // domingo
  });

  it('soma dias atravessando meses e anos', () => {
    expect(somarDias('2026-11-30', 7)).toBe('2026-12-07');
    expect(somarDias('2026-12-28', 7)).toBe('2027-01-04');
    expect(somarDias('2026-12-01', -7)).toBe('2026-11-24');
  });

  it('monta data/hora no formato do LocalDateTime do backend', () => {
    expect(montarDataHora('2026-12-01', '14:30')).toBe('2026-12-01T14:30:00');
  });

  it('rotula o dia da semana', () => {
    expect(rotuloDia('2026-12-01')).toBe('Terça, 01/12');
  });

  it('agrupa por dia em ordem de horário', () => {
    const grupos = agruparPorDia([
      { id: 2, dataHoraInicio: '2026-12-01T15:00:00' },
      { id: 1, dataHoraInicio: '2026-12-01T09:00:00' },
      { id: 3, dataHoraInicio: '2026-12-02T10:00:00' },
    ]);
    expect(Object.keys(grupos)).toEqual(['2026-12-01', '2026-12-02']);
    expect(grupos['2026-12-01'].map((a) => a.id)).toEqual([1, 2]);
  });

  it.each([
    ['AGENDADA', { confirmar: true, realizar: true, remarcar: true, cancelar: true }],
    ['CONFIRMADA', { confirmar: false, realizar: true, remarcar: true, cancelar: true }],
    ['REALIZADA', { confirmar: false, realizar: false, remarcar: false, cancelar: false }],
    ['CANCELADA', { confirmar: false, realizar: false, remarcar: false, cancelar: false }],
  ])('ações permitidas para %s', (status, esperado) => {
    expect(acoesPermitidas(status)).toEqual(esperado);
  });
});

describe('validarAgendamento', () => {
  const agora = '2026-11-30T12:00:00';
  const valido = { pacienteId: '1', data: '2026-12-01', horaInicio: '09:00', horaFim: '10:00' };

  it('aceita um agendamento futuro válido', () => {
    expect(validarAgendamento(valido, agora)).toEqual({});
  });

  it('exige paciente, data e horários', () => {
    const erros = validarAgendamento({ pacienteId: '', data: '', horaInicio: '', horaFim: '' }, agora);
    expect(Object.keys(erros).sort()).toEqual(['data', 'horaFim', 'horaInicio', 'pacienteId']);
  });

  it('recusa término igual ou anterior ao início', () => {
    expect(validarAgendamento({ ...valido, horaFim: '09:00' }, agora).horaFim).toBeTruthy();
    expect(validarAgendamento({ ...valido, horaFim: '08:30' }, agora).horaFim).toBeTruthy();
  });

  it('recusa horário no passado', () => {
    const erros = validarAgendamento({ ...valido, data: '2026-11-30', horaInicio: '11:00', horaFim: '11:30' }, agora);
    expect(erros.horaInicio).toBe('O agendamento deve ser para uma data e hora futuras.');
  });
});

// ---------- tela da agenda ----------

const ag = (id, inicio, fim, status = 'AGENDADA', extra = {}) => ({
  id, pacienteId: 10 + id, pacienteNome: `Paciente ${id}`, etapaId: null,
  dataHoraInicio: inicio, dataHoraFim: fim, status, observacoes: null, ...extra,
});

const props = () => ({ onNovo: vi.fn(), onRemarcar: vi.fn(), onProntuario: vi.fn() });

describe('Agenda', () => {
  it('busca a semana inteira (segunda 00:00 até a segunda seguinte)', async () => {
    agendamentosApi.listarPorIntervalo.mockResolvedValue([]);
    render(<Agenda semanaInicial="2026-12-02" {...props()} />);

    await screen.findByText('Nenhuma consulta agendada nesta semana.');
    expect(agendamentosApi.listarPorIntervalo).toHaveBeenCalledWith('2026-11-30T00:00:00', '2026-12-07T00:00:00');
  });

  it('agrupa as consultas por dia e mostra horário, paciente e status', async () => {
    agendamentosApi.listarPorIntervalo.mockResolvedValue([
      ag(1, '2026-12-01T09:00:00', '2026-12-01T10:00:00', 'CONFIRMADA'),
      ag(2, '2026-12-02T14:00:00', '2026-12-02T14:30:00', 'AGENDADA', { observacoes: 'Retorno' }),
    ]);
    render(<Agenda semanaInicial="2026-12-01" {...props()} />);

    expect(await screen.findByText('Terça, 01/12')).toBeTruthy();
    expect(screen.getByText('Quarta, 02/12')).toBeTruthy();
    expect(screen.getByText('09:00 – 10:00')).toBeTruthy();
    expect(screen.getByText('Confirmada')).toBeTruthy();
    expect(screen.getByText('Retorno')).toBeTruthy();
    expect(screen.getByText('2 consultas na semana')).toBeTruthy();
  });

  it('navega para a próxima semana', async () => {
    agendamentosApi.listarPorIntervalo.mockResolvedValue([]);
    render(<Agenda semanaInicial="2026-11-30" {...props()} />);
    await screen.findByText('Nenhuma consulta agendada nesta semana.');

    fireEvent.click(screen.getByLabelText('Próxima semana'));
    await waitFor(() =>
      expect(agendamentosApi.listarPorIntervalo).toHaveBeenLastCalledWith('2026-12-07T00:00:00', '2026-12-14T00:00:00')
    );
  });

  it('confirma uma consulta e recarrega a agenda', async () => {
    agendamentosApi.listarPorIntervalo
      .mockResolvedValueOnce([ag(1, '2026-12-01T09:00:00', '2026-12-01T10:00:00')])
      .mockResolvedValueOnce([ag(1, '2026-12-01T09:00:00', '2026-12-01T10:00:00', 'CONFIRMADA')]);
    agendamentosApi.confirmar.mockResolvedValue({});
    render(<Agenda semanaInicial="2026-12-01" {...props()} />);

    fireEvent.click(await screen.findByText('Confirmar'));
    await waitFor(() => expect(agendamentosApi.confirmar).toHaveBeenCalledWith(1));
    expect(await screen.findByText('Confirmada')).toBeTruthy();
  });

  it('só cancela depois da confirmação do usuário', async () => {
    agendamentosApi.listarPorIntervalo.mockResolvedValue([ag(1, '2026-12-01T09:00:00', '2026-12-01T10:00:00')]);
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValue(false);
    render(<Agenda semanaInicial="2026-12-01" {...props()} />);

    fireEvent.click(await screen.findByText('Cancelar'));
    expect(confirmar).toHaveBeenCalled();
    expect(agendamentosApi.cancelar).not.toHaveBeenCalled();
    confirmar.mockRestore();
  });

  it('não oferece ações para consultas canceladas ou realizadas', async () => {
    agendamentosApi.listarPorIntervalo.mockResolvedValue([
      ag(1, '2026-12-01T09:00:00', '2026-12-01T10:00:00', 'CANCELADA'),
      ag(2, '2026-12-01T11:00:00', '2026-12-01T12:00:00', 'REALIZADA'),
    ]);
    render(<Agenda semanaInicial="2026-12-01" {...props()} />);

    await screen.findByText('Cancelada');
    const tabela = screen.getByRole('table');
    expect(within(tabela).queryByRole('button', { name: /Confirmar|Realizada|Remarcar|Cancelar/ })).toBeNull();
    expect(screen.getByText('1 consulta na semana')).toBeTruthy(); // canceladas não contam
  });

  it('exibe a mensagem de erro da API', async () => {
    agendamentosApi.listarPorIntervalo.mockRejectedValue(new Error('Não foi possível conectar ao servidor.'));
    render(<Agenda semanaInicial="2026-12-01" {...props()} />);
    expect(await screen.findByText('Não foi possível conectar ao servidor.')).toBeTruthy();
  });
});

// ---------- formulário ----------

describe('AgendamentoForm', () => {
  const pacientes = [
    { id: 1, nome: 'Maria Silva', cpf: '52998224725' },
    { id: 2, nome: 'João Souza', cpf: '11144477735' },
  ];

  const preencher = ({ data = '2099-12-01', inicio = '09:00', fim } = {}) => {
    fireEvent.change(screen.getByLabelText(/Data/), { target: { value: data } });
    fireEvent.change(screen.getByLabelText(/Início/), { target: { value: inicio } });
    if (fim) fireEvent.change(screen.getByLabelText(/Término/), { target: { value: fim } });
  };

  it('agenda enviando data/hora no formato do backend e sugerindo 1 hora de duração', async () => {
    pacientesApi.listar.mockResolvedValue(pacientes);
    planosApi.listar.mockResolvedValue([]);
    agendamentosApi.criar.mockResolvedValue({ id: 99 });
    const onSalvo = vi.fn();
    render(<AgendamentoForm pacienteIdInicial={1} onSalvo={onSalvo} onCancelar={vi.fn()} />);

    await screen.findByText('Nova consulta');
    preencher();
    expect(screen.getByLabelText(/Término/).value).toBe('10:00');
    fireEvent.click(screen.getByText('Agendar'));

    await waitFor(() =>
      expect(agendamentosApi.criar).toHaveBeenCalledWith({
        pacienteId: 1,
        dataHoraInicio: '2099-12-01T09:00:00',
        dataHoraFim: '2099-12-01T10:00:00',
        etapaId: null,
        observacoes: null,
      })
    );
    expect(onSalvo).toHaveBeenCalledWith('2099-12-01T09:00:00');
  });

  it('mostra o conflito de horário devolvido pelo backend (409)', async () => {
    pacientesApi.listar.mockResolvedValue(pacientes);
    planosApi.listar.mockResolvedValue([]);
    agendamentosApi.criar.mockRejectedValue(
      Object.assign(new Error('Já existe um agendamento ativo neste horário.'), { status: 409 })
    );
    const onSalvo = vi.fn();
    render(<AgendamentoForm pacienteIdInicial={1} onSalvo={onSalvo} onCancelar={vi.fn()} />);

    await screen.findByText('Nova consulta');
    preencher();
    fireEvent.click(screen.getByText('Agendar'));

    expect(await screen.findByRole('alert')).toBeTruthy();
    expect(screen.getByText('Já existe um agendamento ativo neste horário.')).toBeTruthy();
    expect(onSalvo).not.toHaveBeenCalled();
  });

  it('não envia com campos obrigatórios em branco', async () => {
    pacientesApi.listar.mockResolvedValue(pacientes);
    render(<AgendamentoForm onSalvo={vi.fn()} onCancelar={vi.fn()} />);

    await screen.findByText('Nova consulta');
    fireEvent.click(screen.getByText('Agendar'));

    expect(await screen.findByText('Selecione o paciente.')).toBeTruthy();
    expect(agendamentosApi.criar).not.toHaveBeenCalled();
  });

  it('lista para vínculo só as etapas pendentes de planos ativos do paciente', async () => {
    pacientesApi.listar.mockResolvedValue(pacientes);
    planosApi.listar.mockResolvedValue([
      { id: 1, titulo: 'Canal', status: 'ATIVO', etapas: [
        { id: 11, ordem: 1, procedimento: 'Abertura', status: 'CONCLUIDA' },
        { id: 12, ordem: 2, procedimento: 'Obturação', status: 'PENDENTE' },
      ] },
      { id: 2, titulo: 'Clareamento', status: 'EM_ELABORACAO', etapas: [
        { id: 21, ordem: 1, procedimento: 'Moldagem', status: 'PENDENTE' },
      ] },
    ]);
    render(<AgendamentoForm pacienteIdInicial={1} onSalvo={vi.fn()} onCancelar={vi.fn()} />);

    expect(await screen.findByText('Canal — 2. Obturação')).toBeTruthy();
    expect(screen.queryByText(/Abertura/)).toBeNull();
    expect(screen.queryByText(/Moldagem/)).toBeNull();
  });

  it('na remarcação carrega os dados e não permite trocar o paciente', async () => {
    pacientesApi.listar.mockResolvedValue(pacientes);
    planosApi.listar.mockResolvedValue([]);
    agendamentosApi.buscar.mockResolvedValue(
      ag(5, '2099-12-03T15:00:00', '2099-12-03T15:45:00', 'AGENDADA', { pacienteId: 2, observacoes: 'Retorno' })
    );
    agendamentosApi.atualizar.mockResolvedValue({});
    render(<AgendamentoForm id={5} onSalvo={vi.fn()} onCancelar={vi.fn()} />);

    await screen.findByText('Remarcar consulta');
    expect(screen.getByLabelText(/Paciente/).disabled).toBe(true);
    expect(screen.getByLabelText(/Paciente/).value).toBe('2');
    expect(screen.getByLabelText(/Término/).value).toBe('15:45');

    fireEvent.change(screen.getByLabelText(/Início/), { target: { value: '16:00' } });
    fireEvent.change(screen.getByLabelText(/Término/), { target: { value: '16:45' } });
    fireEvent.click(screen.getByText('Salvar alterações'));

    await waitFor(() =>
      expect(agendamentosApi.atualizar).toHaveBeenCalledWith(5, expect.objectContaining({
        pacienteId: 2,
        dataHoraInicio: '2099-12-03T16:00:00',
        dataHoraFim: '2099-12-03T16:45:00',
        observacoes: 'Retorno',
      }))
    );
  });
});
