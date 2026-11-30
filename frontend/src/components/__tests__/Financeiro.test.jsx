import { describe, it, expect, vi, afterEach } from 'vitest';
import { render, screen, cleanup, fireEvent, waitFor } from '@testing-library/react';
import FinanceiroPlano from '../FinanceiroPlano.jsx';
import { validarFinanceiro, formatarMoeda } from '../../utils/financeiro.js';
import { hojeIso } from '../../utils/formatters.js';

afterEach(cleanup);

// Parcelas de um plano de R$ 300 em 3 vezes: a 1ª venceu e não foi paga,
// a 2ª foi paga via Pix, a 3ª ainda não venceu.
const parcelas = [
  { id: 1, numero: 1, valor: 100, vencimento: '2026-10-10', status: 'PENDENTE',
    formaPagamento: null, dataBaixa: null, emAtraso: true },
  { id: 2, numero: 2, valor: 100, vencimento: '2026-11-10', status: 'PAGO',
    formaPagamento: 'PIX', dataBaixa: '2026-11-10', emAtraso: false },
  { id: 3, numero: 3, valor: 100, vencimento: '2026-12-10', status: 'PENDENTE',
    formaPagamento: null, dataBaixa: null, emAtraso: false },
];

const planoComFinanceiro = (lista = parcelas) => ({
  id: 7,
  financeiro: {
    valorTotal: 300, desconto: 0, valorFinal: 300, numeroParcelas: 3,
    totalPago: 100, totalEmAberto: 200, totalEmAtraso: 100, parcelas: lista,
  },
});

describe('validarFinanceiro', () => {
  const valido = { valorTotal: '1200', desconto: '200', numeroParcelas: '4', primeiroVencimento: '2026-12-10' };

  it('aceita um financeiro válido', () => {
    expect(validarFinanceiro(valido)).toEqual({});
  });

  it('recusa desconto igual ou maior que o valor total', () => {
    const erros = validarFinanceiro({ ...valido, desconto: '1200' });
    expect(erros.desconto).toBe('O desconto deve ser menor que o valor total.');
  });

  it('recusa valor total zero ou vazio', () => {
    expect(validarFinanceiro({ ...valido, valorTotal: '' }).valorTotal).toBeTruthy();
    expect(validarFinanceiro({ ...valido, valorTotal: '0' }).valorTotal).toBeTruthy();
  });

  it.each(['0', '61', '2.5', ''])('recusa número de parcelas inválido (%s)', (n) => {
    expect(validarFinanceiro({ ...valido, numeroParcelas: n }).numeroParcelas).toBeTruthy();
  });

  it('exige o primeiro vencimento', () => {
    expect(validarFinanceiro({ ...valido, primeiroVencimento: '' }).primeiroVencimento).toBeTruthy();
  });
});

describe('formatarMoeda', () => {
  it('formata em reais no padrão brasileiro', () => {
    expect(formatarMoeda(1234.5)).toMatch(/R\$\s?1\.234,50/);
  });
});

describe('FinanceiroPlano - exibição', () => {
  it('destaca visualmente a parcela em atraso com texto, não só cor', () => {
    const { container } = render(
      <FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />
    );

    const linhas = container.querySelectorAll('tr.parcela');
    expect(linhas[0].className).toContain('em-atraso');
    expect(linhas[1].className).not.toContain('em-atraso');
    expect(screen.getByText('⚠ Em atraso')).toBeTruthy();
    expect(screen.getByRole('alert').textContent).toBe('Há 1 parcela em atraso.');
  });

  it('mostra data e forma da baixa nas parcelas pagas', () => {
    render(<FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />);

    expect(screen.getByText('10/11/2026 · Pix')).toBeTruthy();
  });

  it('oferece "Dar baixa" só nas parcelas pendentes', () => {
    render(<FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />);

    expect(screen.getAllByRole('button', { name: 'Dar baixa' })).toHaveLength(2);
  });

  it('não permite redefinir o financeiro depois de haver parcela paga', () => {
    render(<FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />);

    expect(screen.queryByRole('button', { name: 'Editar condições' })).toBeNull();
  });

  it('permite redefinir quando nenhuma parcela foi paga', () => {
    const pendentes = parcelas.map((p) => ({ ...p, status: 'PENDENTE', formaPagamento: null, dataBaixa: null }));
    render(<FinanceiroPlano plano={planoComFinanceiro(pendentes)} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />);

    expect(screen.getByRole('button', { name: 'Editar condições' })).toBeTruthy();
  });
});

describe('FinanceiroPlano - baixa de parcela', () => {
  it('registra a baixa com a forma de pagamento escolhida', async () => {
    const onDarBaixa = vi.fn().mockResolvedValue(undefined);
    render(<FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={onDarBaixa} />);

    fireEvent.click(screen.getAllByRole('button', { name: 'Dar baixa' })[0]);
    fireEvent.change(screen.getByLabelText('Forma de pagamento da parcela 1'), {
      target: { value: 'PIX' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    await waitFor(() => expect(onDarBaixa).toHaveBeenCalledTimes(1));
    expect(onDarBaixa).toHaveBeenCalledWith(7, 1, { formaPagamento: 'PIX', dataPagamento: hojeIso() });
  });

  it('exige a forma de pagamento antes de dar baixa', () => {
    const onDarBaixa = vi.fn();
    render(<FinanceiroPlano plano={planoComFinanceiro()} onDefinir={vi.fn()} onDarBaixa={onDarBaixa} />);

    fireEvent.click(screen.getAllByRole('button', { name: 'Dar baixa' })[0]);
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    expect(screen.getByText('Informe a forma de pagamento.')).toBeTruthy();
    expect(onDarBaixa).not.toHaveBeenCalled();
  });
});

describe('FinanceiroPlano - definição do pagamento', () => {
  it('mostra o formulário quando o plano ainda não tem financeiro', () => {
    render(<FinanceiroPlano plano={{ id: 7, financeiro: null }} onDefinir={vi.fn()} onDarBaixa={vi.fn()} />);

    expect(screen.getByRole('heading', { name: 'Definir pagamento' })).toBeTruthy();
  });

  it('não envia um financeiro inválido', () => {
    const onDefinir = vi.fn();
    render(<FinanceiroPlano plano={{ id: 7, financeiro: null }} onDefinir={onDefinir} onDarBaixa={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: 'Salvar pagamento' }));

    expect(screen.getByText('Informe um valor total maior que zero.')).toBeTruthy();
    expect(onDefinir).not.toHaveBeenCalled();
  });

  it('envia valor, desconto, parcelas e 1º vencimento como números', async () => {
    const onDefinir = vi.fn().mockResolvedValue(undefined);
    render(<FinanceiroPlano plano={{ id: 7, financeiro: null }} onDefinir={onDefinir} onDarBaixa={vi.fn()} />);

    fireEvent.change(screen.getByLabelText('Valor total (R$)'), { target: { value: '1200' } });
    fireEvent.change(screen.getByLabelText('Desconto (R$)'), { target: { value: '200' } });
    fireEvent.change(screen.getByLabelText('Número de parcelas'), { target: { value: '4' } });
    fireEvent.change(screen.getByLabelText('1º vencimento'), { target: { value: '2026-12-10' } });
    fireEvent.click(screen.getByRole('button', { name: 'Salvar pagamento' }));

    await waitFor(() => expect(onDefinir).toHaveBeenCalledTimes(1));
    expect(onDefinir).toHaveBeenCalledWith(7, {
      valorTotal: 1200,
      desconto: 200,
      numeroParcelas: 4,
      primeiroVencimento: '2026-12-10',
    });
  });
});
