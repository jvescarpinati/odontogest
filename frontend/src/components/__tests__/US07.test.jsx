import { describe, it, expect, vi, afterEach, beforeEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor } from '@testing-library/react';
import DocumentosPaciente from '../DocumentosPaciente.jsx';
import { agendamentosApi, documentosApi } from '../../api.js';

vi.mock('../../api.js', () => ({
  documentosApi: {
    modelos: vi.fn(),
    previa: vi.fn(),
    emitir: vi.fn(),
    listarPorPaciente: vi.fn(),
    urlPdf: (id) => `/api/documentos/${id}/pdf`,
  },
  agendamentosApi: { listarPorPaciente: vi.fn() },
}));

afterEach(cleanup);
beforeEach(() => vi.resetAllMocks());

const paciente = { id: 7, nome: 'Maria Silva', cpf: '52998224725' };

const modelos = [
  { codigo: 'ATESTADO_COMPARECIMENTO', nome: 'Atestado de comparecimento', vias: 1, textoPadrao: '...' },
  { codigo: 'RECEITA_SIMPLES', nome: 'Receita simples', vias: 1, textoPadrao: '...' },
  { codigo: 'RECEITA_CONTROLE_ESPECIAL', nome: 'Receita de controle especial', vias: 2, textoPadrao: '...' },
];

const consultas = [
  { id: 3, dataHoraInicio: '2026-11-20T09:00:00', status: 'REALIZADA' },
  { id: 4, dataHoraInicio: '2026-11-25T10:00:00', status: 'CANCELADA' },
  { id: 5, dataHoraInicio: '2026-11-28T14:00:00', status: 'CONFIRMADA' },
];

const previa = (texto) => ({ texto, dentistaNome: 'Dra. Ana Ribeiro', dentistaCro: 'CRO-MG 12345' });

function prepararApi({ documentos = [] } = {}) {
  documentosApi.listarPorPaciente.mockResolvedValue(documentos);
  documentosApi.modelos.mockResolvedValue(modelos);
  agendamentosApi.listarPorPaciente.mockResolvedValue(consultas);
  documentosApi.previa.mockImplementation((_, modelo, agendamentoId) =>
    Promise.resolve(previa(`Texto ${modelo}${agendamentoId ? ` consulta ${agendamentoId}` : ''}`))
  );
}

async function abrirFormulario() {
  render(<DocumentosPaciente paciente={paciente} />);
  fireEvent.click(await screen.findByText('+ Emitir documento'));
  await screen.findByDisplayValue('Texto ATESTADO_COMPARECIMENTO');
}

describe('DocumentosPaciente', () => {
  it('mostra o estado vazio e a lista de documentos emitidos com link para o PDF', async () => {
    prepararApi({
      documentos: [{ id: 9, modeloNome: 'Receita simples', emitidoEm: '2026-11-30T10:15:00', consultaInicio: null }],
    });
    render(<DocumentosPaciente paciente={paciente} />);

    const link = await screen.findByText('Abrir PDF');
    expect(link.getAttribute('href')).toBe('/api/documentos/9/pdf');
    expect(link.getAttribute('target')).toBe('_blank');
    expect(screen.getByText('Receita simples')).toBeTruthy();
    expect(screen.getByText('30/11/2026 10:15')).toBeTruthy();
  });

  it('preenche automaticamente paciente, CPF e dentista responsável', async () => {
    prepararApi();
    await abrirFormulario();

    expect(screen.getByText('Maria Silva · CPF 529.982.247-25')).toBeTruthy();
    expect(screen.getByText('Dra. Ana Ribeiro · CRO-MG 12345')).toBeTruthy();
    expect(documentosApi.previa).toHaveBeenCalledWith(7, 'ATESTADO_COMPARECIMENTO', null);
  });

  it('recarrega o texto ao trocar o modelo ou a consulta', async () => {
    prepararApi();
    await abrirFormulario();

    fireEvent.change(screen.getByLabelText('Modelo'), { target: { value: 'RECEITA_SIMPLES' } });
    expect(await screen.findByDisplayValue('Texto RECEITA_SIMPLES')).toBeTruthy();

    fireEvent.change(screen.getByLabelText('Consulta (opcional)'), { target: { value: '5' } });
    expect(await screen.findByDisplayValue('Texto RECEITA_SIMPLES consulta 5')).toBeTruthy();
  });

  it('não oferece consultas canceladas para vínculo', async () => {
    prepararApi();
    await abrirFormulario();

    const opcoes = [...screen.getByLabelText('Consulta (opcional)').options].map((o) => o.textContent);
    expect(opcoes).toEqual(['Sem vínculo com consulta', '28/11/2026 14:00 · Confirmada', '20/11/2026 09:00 · Realizada']);
  });

  it('avisa que a receita de controle especial sai em duas vias', async () => {
    prepararApi();
    await abrirFormulario();

    fireEvent.change(screen.getByLabelText('Modelo'), { target: { value: 'RECEITA_CONTROLE_ESPECIAL' } });
    expect(await screen.findByText('Este modelo é impresso em 2 vias (farmácia e paciente).')).toBeTruthy();
  });

  it('emite com o texto editado e abre o PDF em nova aba', async () => {
    prepararApi();
    const aba = { location: { href: '' }, close: vi.fn() };
    const abrir = vi.spyOn(window, 'open').mockReturnValue(aba);
    documentosApi.emitir.mockResolvedValue({
      id: 12, modeloNome: 'Atestado de comparecimento', emitidoEm: '2026-11-30T11:00:00', consultaInicio: null,
    });
    await abrirFormulario();

    fireEvent.change(screen.getByLabelText('Consulta (opcional)'), { target: { value: '3' } });
    const texto = await screen.findByDisplayValue('Texto ATESTADO_COMPARECIMENTO consulta 3');
    fireEvent.change(texto, { target: { value: 'Texto revisado pelo dentista' } });
    fireEvent.click(screen.getByText('Emitir e abrir PDF'));

    await waitFor(() =>
      expect(documentosApi.emitir).toHaveBeenCalledWith({
        pacienteId: 7,
        modelo: 'ATESTADO_COMPARECIMENTO',
        agendamentoId: 3,
        texto: 'Texto revisado pelo dentista',
      })
    );
    expect(abrir).toHaveBeenCalledWith('', '_blank');
    await waitFor(() => expect(aba.location.href).toBe('/api/documentos/12/pdf'));
    expect(await screen.findByText('Abrir PDF')).toBeTruthy(); // entrou na lista
    abrir.mockRestore();
  });

  it('não emite documento com texto em branco', async () => {
    prepararApi();
    const abrir = vi.spyOn(window, 'open');
    await abrirFormulario();

    fireEvent.change(screen.getByDisplayValue('Texto ATESTADO_COMPARECIMENTO'), { target: { value: '   ' } });
    fireEvent.click(screen.getByText('Emitir e abrir PDF'));

    expect(await screen.findByText('O texto do documento não pode ficar em branco.')).toBeTruthy();
    expect(documentosApi.emitir).not.toHaveBeenCalled();
    expect(abrir).not.toHaveBeenCalled();
    abrir.mockRestore();
  });

  it('fecha a aba aberta e mostra o erro se a emissão falhar', async () => {
    prepararApi();
    const aba = { location: { href: '' }, close: vi.fn() };
    const abrir = vi.spyOn(window, 'open').mockReturnValue(aba);
    documentosApi.emitir.mockRejectedValue(new Error('A consulta informada não pertence a este paciente.'));
    await abrirFormulario();

    fireEvent.click(screen.getByText('Emitir e abrir PDF'));

    expect(await screen.findByText('A consulta informada não pertence a este paciente.')).toBeTruthy();
    expect(aba.close).toHaveBeenCalled();
    abrir.mockRestore();
  });
});
