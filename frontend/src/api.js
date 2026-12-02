// Comunicação com o backend. O Vite repassa /api para http://localhost:8080 (ver vite.config.js).
const BASE = '/api/pacientes';

export class ApiError extends Error {
  constructor(mensagem, status, campos = {}) {
    super(mensagem);
    this.status = status;
    this.campos = campos; // erros por campo vindos do GlobalExceptionHandler
  }
}

async function request(url, options = {}) {
  let res;
  try {
    res = await fetch(url, {
      headers: { 'Content-Type': 'application/json' },
      ...options,
    });
  } catch {
    throw new ApiError('Não foi possível conectar ao servidor. O backend está rodando?', 0);
  }

  if (res.status === 204) return null;

  const body = await res.json().catch(() => null);
  if (!res.ok) {
    throw new ApiError(
      body?.mensagem || `Erro ${res.status}`,
      res.status,
      body?.campos || {}
    );
  }
  return body;
}

export const pacientesApi = {
  listar: (busca) =>
    request(busca ? `${BASE}?busca=${encodeURIComponent(busca)}` : BASE),
  buscar: (id) => request(`${BASE}/${id}`),
  criar: (dados) => request(BASE, { method: 'POST', body: JSON.stringify(dados) }),
  atualizar: (id, dados) =>
    request(`${BASE}/${id}`, { method: 'PUT', body: JSON.stringify(dados) }),
  // US05: linha do tempo de evoluções clínicas do paciente
  evolucoes: (id) => request(`${BASE}/${id}/evolucoes`),
};

const PLANOS = '/api/planos-tratamento';
const post = (url, dados) => request(url, { method: 'POST', body: JSON.stringify(dados ?? {}) });

export const planosApi = {
  listar: (pacienteId) => request(`${PLANOS}?pacienteId=${pacienteId}`),
  // US08: ortodontico marca o plano como tratamento com manutenção periódica
  criar: (pacienteId, titulo, ortodontico = false) => post(PLANOS, { pacienteId, titulo, ortodontico }),
  adicionarEtapa: (planoId, procedimento) => post(`${PLANOS}/${planoId}/etapas`, { procedimento }),
  // US03: a nova ordem deve trazer os ids de todas as etapas do plano
  reordenarEtapas: (planoId, idsOrdenados) =>
    request(`${PLANOS}/${planoId}/etapas/ordem`, { method: 'PUT', body: JSON.stringify({ idsOrdenados }) }),
  removerEtapa: (planoId, etapaId) =>
    request(`${PLANOS}/${planoId}/etapas/${etapaId}`, { method: 'DELETE' }),
  alterarStatus: (planoId, status) =>
    request(`${PLANOS}/${planoId}/status`, { method: 'PATCH', body: JSON.stringify({ status }) }),
  // US05: conclui a etapa e registra as observações do atendimento
  concluirEtapa: (planoId, etapaId, observacoes) =>
    post(`${PLANOS}/${planoId}/etapas/${etapaId}/conclusao`, { observacoes }),
  // US06: define valor total, desconto e parcelamento do plano
  definirFinanceiro: (planoId, dados) =>
    request(`${PLANOS}/${planoId}/financeiro`, { method: 'PUT', body: JSON.stringify(dados) }),
  // US06: dá baixa em uma parcela, com a forma de pagamento usada
  darBaixaParcela: (planoId, parcelaId, dados) =>
    post(`${PLANOS}/${planoId}/parcelas/${parcelaId}/baixa`, dados),
};

// US02: anamnese (uma por paciente). O POST cria ou atualiza.
const ANAMNESES = '/api/anamneses';

export const anamneseApi = {
  buscar: (pacienteId) => request(`${ANAMNESES}/paciente/${pacienteId}`),
  salvar: (pacienteId, dados) => post(ANAMNESES, { ...dados, pacienteId }),
};

// US04: agendamentos de consultas
const AGENDAMENTOS = '/api/agendamentos';
const patch = (url) => request(url, { method: 'PATCH' });

export const agendamentosApi = {
  /** inicio e fim no formato "yyyy-MM-ddTHH:mm:ss" (horário local) */
  listarPorIntervalo: (inicio, fim) =>
    request(`${AGENDAMENTOS}?inicio=${encodeURIComponent(inicio)}&fim=${encodeURIComponent(fim)}`),
  listarPorPaciente: (pacienteId) => request(`${AGENDAMENTOS}/paciente/${pacienteId}`),
  buscar: (id) => request(`${AGENDAMENTOS}/${id}`),
  criar: (dados) => post(AGENDAMENTOS, dados),
  atualizar: (id, dados) =>
    request(`${AGENDAMENTOS}/${id}`, { method: 'PUT', body: JSON.stringify(dados) }),
  confirmar: (id) => patch(`${AGENDAMENTOS}/${id}/confirmar`),
  realizar: (id) => patch(`${AGENDAMENTOS}/${id}/realizar`),
  cancelar: (id) => patch(`${AGENDAMENTOS}/${id}/cancelar`),
};

// US07: documentos (receitas, atestados, orientações) em PDF
const DOCUMENTOS = '/api/documentos';

export const documentosApi = {
  modelos: () => request(`${DOCUMENTOS}/modelos`),
  previa: (pacienteId, modelo, agendamentoId) =>
    request(
      `${DOCUMENTOS}/previa?pacienteId=${pacienteId}&modelo=${modelo}` +
        (agendamentoId ? `&agendamentoId=${agendamentoId}` : '')
    ),
  emitir: (dados) => post(DOCUMENTOS, dados),
  listarPorPaciente: (pacienteId) => request(`${DOCUMENTOS}/paciente/${pacienteId}`),
  /** Endereço do PDF (aberto numa nova aba do navegador, pronto para imprimir). */
  urlPdf: (id) => `${DOCUMENTOS}/${id}/pdf`,
};

// US08: painel de retornos e contatos
const RETORNOS = '/api/retornos';

export const retornosApi = {
  pacientes: ({ meses, incluirNuncaConsultados, ocultarComConsultaMarcada }) =>
    request(
      `${RETORNOS}/pacientes?meses=${meses}` +
        `&incluirNuncaConsultados=${incluirNuncaConsultados}` +
        `&ocultarComConsultaMarcada=${ocultarComConsultaMarcada}`
    ),
  ortodonticos: (dias = 30) => request(`${RETORNOS}/ortodonticos?dias=${dias}`),
  registrarContato: (pacienteId, status, observacao) =>
    post(`${RETORNOS}/contatos`, { pacienteId, status, observacao }),
};
