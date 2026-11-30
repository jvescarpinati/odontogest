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
    // GlobalExceptionHandler usa "mensagem"; TratamentoExceptionHandler usa "erro".
    throw new ApiError(
      body?.mensagem || body?.erro || `Erro ${res.status}`,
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
  criar: (pacienteId, titulo) => post(PLANOS, { pacienteId, titulo }),
  adicionarEtapa: (planoId, procedimento) => post(`${PLANOS}/${planoId}/etapas`, { procedimento }),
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
