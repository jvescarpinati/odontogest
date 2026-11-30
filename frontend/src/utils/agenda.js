/**
 * US04 - Funções de apoio da agenda.
 * Todas as datas trabalham no horário LOCAL e em texto ("yyyy-MM-dd", "HH:mm"),
 * no mesmo formato do LocalDateTime do backend. Evitamos toISOString(), que
 * converte para UTC e mudaria o dia/hora.
 */

export const STATUS_AGENDAMENTO = {
  AGENDADA: 'Agendada',
  CONFIRMADA: 'Confirmada',
  REALIZADA: 'Realizada',
  CANCELADA: 'Cancelada',
};

const DIAS_SEMANA = ['Domingo', 'Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado'];

const doisDigitos = (n) => String(n).padStart(2, '0');

/** Date -> "yyyy-MM-dd" (local) */
export function paraIsoData(data) {
  return `${data.getFullYear()}-${doisDigitos(data.getMonth() + 1)}-${doisDigitos(data.getDate())}`;
}

/** "yyyy-MM-dd" -> Date à meia-noite local */
export function deIsoData(iso) {
  const [ano, mes, dia] = iso.split('-').map(Number);
  return new Date(ano, mes - 1, dia);
}

/** Soma dias a uma data "yyyy-MM-dd" e devolve "yyyy-MM-dd". */
export function somarDias(iso, dias) {
  const d = deIsoData(iso);
  d.setDate(d.getDate() + dias);
  return paraIsoData(d);
}

/** Segunda-feira da semana que contém a data "yyyy-MM-dd". */
export function inicioDaSemana(iso) {
  const d = deIsoData(iso);
  const diaSemana = d.getDay(); // 0 = domingo
  const voltar = diaSemana === 0 ? 6 : diaSemana - 1;
  return somarDias(iso, -voltar);
}

/** ("2026-12-01", "14:30") -> "2026-12-01T14:30:00" */
export function montarDataHora(data, hora) {
  return `${data}T${hora.length === 5 ? `${hora}:00` : hora}`;
}

/** "2026-12-01T14:30:00" -> "2026-12-01" */
export const dataDe = (dataHora = '') => dataHora.slice(0, 10);

/** "2026-12-01T14:30:00" -> "14:30" */
export const horaDe = (dataHora = '') => dataHora.slice(11, 16);

/** "2026-12-01" -> "Terça, 01/12" */
export function rotuloDia(iso) {
  const [, mes, dia] = iso.split('-');
  return `${DIAS_SEMANA[deIsoData(iso).getDay()]}, ${dia}/${mes}`;
}

/** Agrupa agendamentos por dia ("yyyy-MM-dd"), mantendo a ordem por horário. */
export function agruparPorDia(agendamentos) {
  const grupos = {};
  [...agendamentos]
    .sort((a, b) => a.dataHoraInicio.localeCompare(b.dataHoraInicio))
    .forEach((a) => {
      const dia = dataDe(a.dataHoraInicio);
      (grupos[dia] ??= []).push(a);
    });
  return grupos;
}

/** Ações disponíveis para cada status (o que faz sentido mostrar na tela). */
export function acoesPermitidas(status) {
  return {
    confirmar: status === 'AGENDADA',
    realizar: status === 'AGENDADA' || status === 'CONFIRMADA',
    remarcar: status === 'AGENDADA' || status === 'CONFIRMADA',
    cancelar: status === 'AGENDADA' || status === 'CONFIRMADA',
  };
}

/** Data/hora atual local em "yyyy-MM-ddTHH:mm:ss" (para comparar com o formulário). */
export function agoraIso() {
  const h = new Date();
  return `${paraIsoData(h)}T${doisDigitos(h.getHours())}:${doisDigitos(h.getMinutes())}:00`;
}

/**
 * Validação do formulário de agendamento (espelha as regras do backend,
 * para dar retorno antes de enviar). Retorna { campo: mensagem }; vazio = válido.
 * O conflito de horário só o backend consegue verificar (409).
 */
export function validarAgendamento({ pacienteId, data, horaInicio, horaFim }, agora = agoraIso()) {
  const erros = {};
  if (!pacienteId) erros.pacienteId = 'Selecione o paciente.';
  if (!data) erros.data = 'Informe a data da consulta.';
  if (!horaInicio) erros.horaInicio = 'Informe o horário de início.';
  if (!horaFim) erros.horaFim = 'Informe o horário de término.';

  if (data && horaInicio && horaFim) {
    if (horaFim <= horaInicio) {
      erros.horaFim = 'O término deve ser depois do início.';
    } else if (montarDataHora(data, horaInicio) <= agora) {
      erros.horaInicio = 'O agendamento deve ser para uma data e hora futuras.';
    }
  }
  return erros;
}
