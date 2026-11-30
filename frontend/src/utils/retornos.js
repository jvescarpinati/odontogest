/** US08 - Rótulos e textos do painel de retornos. */

export const STATUS_CONTATO = {
  CONTATADO: 'Contatado',
  NAO_ATENDEU: 'Não atendeu',
  AGENDADO: 'Agendado',
};

export const OPCOES_PERIODO = [3, 6, 12, 24];

/** 8 -> "há 8 meses"; 1 -> "há 1 mês"; 0 -> "há menos de 1 mês" */
export function textoMeses(meses) {
  if (meses == null) return '';
  if (meses < 1) return 'há menos de 1 mês';
  return meses === 1 ? 'há 1 mês' : `há ${meses} meses`;
}

/** 40 -> "40 dias sem manutenção" */
export function textoDias(dias) {
  return dias === 1 ? '1 dia sem manutenção' : `${dias} dias sem manutenção`;
}
