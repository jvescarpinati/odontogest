/** US06: formas de pagamento aceitas na baixa de uma parcela (valores iguais ao enum do backend). */
export const FORMAS_PAGAMENTO = [
  { valor: 'DINHEIRO', rotulo: 'Dinheiro' },
  { valor: 'CARTAO', rotulo: 'Cartão' },
  { valor: 'PIX', rotulo: 'Pix' },
  { valor: 'BOLETO', rotulo: 'Boleto' },
];

export const MAX_PARCELAS = 60; // mesmo limite do backend

export function rotuloForma(valor) {
  return FORMAS_PAGAMENTO.find((f) => f.valor === valor)?.rotulo ?? '';
}

/** 1234.5 -> "R$ 1.234,50" */
export function formatarMoeda(valor) {
  return Number(valor ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

/**
 * Validação do formulário de financeiro (espelha as regras do backend,
 * para dar feedback antes de enviar). Retorna { campo: mensagem }; vazio = válido.
 */
export function validarFinanceiro({ valorTotal, desconto, numeroParcelas, primeiroVencimento }) {
  const erros = {};
  const total = Number(valorTotal);
  const desc = Number(desconto || 0);

  if (!(total > 0)) {
    erros.valorTotal = 'Informe um valor total maior que zero.';
  } else if (desc < 0) {
    erros.desconto = 'O desconto não pode ser negativo.';
  } else if (desc >= total) {
    erros.desconto = 'O desconto deve ser menor que o valor total.';
  }

  const n = Number(numeroParcelas);
  if (!Number.isInteger(n) || n < 1 || n > MAX_PARCELAS) {
    erros.numeroParcelas = `Informe de 1 a ${MAX_PARCELAS} parcelas.`;
  }

  if (!primeiroVencimento) {
    erros.primeiroVencimento = 'Informe a data do primeiro vencimento.';
  }

  return erros;
}
