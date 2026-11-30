import { useState } from 'react';
import { formatarData, hojeIso } from '../utils/formatters.js';
import {
  FORMAS_PAGAMENTO,
  MAX_PARCELAS,
  formatarMoeda,
  rotuloForma,
  validarFinanceiro,
} from '../utils/financeiro.js';

const FORM_INICIAL = {
  valorTotal: '',
  desconto: '0',
  numeroParcelas: '1',
  primeiroVencimento: hojeIso(),
};

const BAIXA_INICIAL = { formaPagamento: '', dataPagamento: hojeIso() };

/**
 * US06 - Ficha financeira de um plano de tratamento.
 * Define valor, desconto e parcelas; lista as parcelas e destaca as em atraso.
 */
export default function FinanceiroPlano({ plano, onDefinir, onDarBaixa }) {
  const financeiro = plano.financeiro;
  const [editando, setEditando] = useState(false);
  const [form, setForm] = useState(FORM_INICIAL);
  const [erros, setErros] = useState({});
  const [parcelaEmBaixa, setParcelaEmBaixa] = useState(null);
  const [baixa, setBaixa] = useState(BAIXA_INICIAL);
  const [erroBaixa, setErroBaixa] = useState('');
  const [enviando, setEnviando] = useState(false);

  // Não se redefine o financeiro depois que alguma parcela foi paga.
  const podeRedefinir = !financeiro || financeiro.parcelas.every((p) => p.status === 'PENDENTE');

  async function executar(fn) {
    setEnviando(true);
    try {
      await fn();
      return true;
    } catch {
      return false; // a mensagem de erro é exibida pela tela do prontuário
    } finally {
      setEnviando(false);
    }
  }

  function iniciarEdicao() {
    setForm(
      financeiro
        ? {
            valorTotal: String(financeiro.valorTotal),
            desconto: String(financeiro.desconto),
            numeroParcelas: String(financeiro.numeroParcelas),
            primeiroVencimento: financeiro.parcelas[0]?.vencimento ?? hojeIso(),
          }
        : FORM_INICIAL
    );
    setErros({});
    setEditando(true);
  }

  async function salvarFinanceiro(e) {
    e.preventDefault();
    const encontrados = validarFinanceiro(form);
    setErros(encontrados);
    if (Object.keys(encontrados).length) return;

    const ok = await executar(() =>
      onDefinir(plano.id, {
        valorTotal: Number(form.valorTotal),
        desconto: Number(form.desconto || 0),
        numeroParcelas: Number(form.numeroParcelas),
        primeiroVencimento: form.primeiroVencimento,
      })
    );
    if (ok) setEditando(false);
  }

  async function confirmarBaixa(e, parcelaId) {
    e.preventDefault();
    if (!baixa.formaPagamento) {
      setErroBaixa('Informe a forma de pagamento.');
      return;
    }
    setErroBaixa('');
    const ok = await executar(() =>
      onDarBaixa(plano.id, parcelaId, {
        formaPagamento: baixa.formaPagamento,
        dataPagamento: baixa.dataPagamento,
      })
    );
    if (ok) setParcelaEmBaixa(null);
  }

  // Formulário de definição / edição do financeiro
  if (!financeiro || editando) {
    const campo = (nome) => erros[nome] && <span className="campo-erro">{erros[nome]}</span>;
    return (
      <section className="financeiro">
        <h4>{financeiro ? 'Editar condições de pagamento' : 'Definir pagamento'}</h4>
        <form className="financeiro-form" onSubmit={salvarFinanceiro} noValidate>
          <label className="campo">
            Valor total (R$)
            <input
              type="number" min="0.01" step="0.01"
              value={form.valorTotal}
              onChange={(e) => setForm({ ...form, valorTotal: e.target.value })}
            />
            {campo('valorTotal')}
          </label>
          <label className="campo">
            Desconto (R$)
            <input
              type="number" min="0" step="0.01"
              value={form.desconto}
              onChange={(e) => setForm({ ...form, desconto: e.target.value })}
            />
            {campo('desconto')}
          </label>
          <label className="campo">
            Número de parcelas
            <input
              type="number" min="1" max={MAX_PARCELAS} step="1"
              value={form.numeroParcelas}
              onChange={(e) => setForm({ ...form, numeroParcelas: e.target.value })}
            />
            {campo('numeroParcelas')}
          </label>
          <label className="campo">
            1º vencimento
            <input
              type="date"
              value={form.primeiroVencimento}
              onChange={(e) => setForm({ ...form, primeiroVencimento: e.target.value })}
            />
            {campo('primeiroVencimento')}
          </label>
          <div className="botoes">
            {financeiro && (
              <button type="button" className="btn" onClick={() => setEditando(false)}>
                Cancelar
              </button>
            )}
            <button type="submit" className="btn primario" disabled={enviando}>
              Salvar pagamento
            </button>
          </div>
        </form>
      </section>
    );
  }

  const atrasadas = financeiro.parcelas.filter((p) => p.emAtraso).length;

  return (
    <section className="financeiro">
      <div className="financeiro-topo">
        <h4>Pagamento</h4>
        {podeRedefinir && (
          <button className="btn" onClick={iniciarEdicao}>Editar condições</button>
        )}
      </div>

      <dl className="resumo-financeiro">
        <div><dt>Valor total</dt><dd>{formatarMoeda(financeiro.valorTotal)}</dd></div>
        <div><dt>Desconto</dt><dd>{formatarMoeda(financeiro.desconto)}</dd></div>
        <div><dt>Valor final</dt><dd>{formatarMoeda(financeiro.valorFinal)}</dd></div>
        <div><dt>Pago</dt><dd>{formatarMoeda(financeiro.totalPago)}</dd></div>
        <div><dt>Em aberto</dt><dd>{formatarMoeda(financeiro.totalEmAberto)}</dd></div>
        <div className={financeiro.totalEmAtraso > 0 ? 'destaque-atraso' : ''}>
          <dt>Em atraso</dt>
          <dd>{formatarMoeda(financeiro.totalEmAtraso)}</dd>
        </div>
      </dl>

      {atrasadas > 0 && (
        <div className="alerta erro" role="alert">
          {atrasadas === 1 ? 'Há 1 parcela em atraso.' : `Há ${atrasadas} parcelas em atraso.`}
        </div>
      )}

      <div className="tabela-scroll">
        <table className="parcelas">
          <thead>
            <tr>
              <th>Parcela</th>
              <th>Valor</th>
              <th>Vencimento</th>
              <th>Situação</th>
              <th>Baixa</th>
              <th><span className="sr-only">Ações</span></th>
            </tr>
          </thead>
          <tbody>
            {financeiro.parcelas.map((p) => {
              const paga = p.status === 'PAGO';
              const classe = p.emAtraso ? 'em-atraso' : paga ? 'paga' : 'pendente';
              return (
                <tr key={p.id} className={`parcela ${classe}`}>
                  <td>{p.numero}/{financeiro.numeroParcelas}</td>
                  <td>{formatarMoeda(p.valor)}</td>
                  <td>{formatarData(p.vencimento)}</td>
                  <td>
                    {paga && <span className="selo concluido">Pago</span>}
                    {p.emAtraso && <span className="selo atraso">⚠ Em atraso</span>}
                    {!paga && !p.emAtraso && <span className="selo">Pendente</span>}
                  </td>
                  <td>
                    {paga
                      ? `${formatarData(p.dataBaixa)} · ${rotuloForma(p.formaPagamento)}`
                      : '—'}
                  </td>
                  <td className="acao-parcela">
                    {!paga && parcelaEmBaixa !== p.id && (
                      <button
                        className="btn"
                        onClick={() => {
                          setParcelaEmBaixa(p.id);
                          setBaixa(BAIXA_INICIAL);
                          setErroBaixa('');
                        }}
                      >
                        Dar baixa
                      </button>
                    )}
                    {parcelaEmBaixa === p.id && (
                      <form className="baixa-form" onSubmit={(e) => confirmarBaixa(e, p.id)} noValidate>
                        <select
                          aria-label={`Forma de pagamento da parcela ${p.numero}`}
                          value={baixa.formaPagamento}
                          onChange={(e) => setBaixa({ ...baixa, formaPagamento: e.target.value })}
                        >
                          <option value="">Forma de pagamento</option>
                          {FORMAS_PAGAMENTO.map((f) => (
                            <option key={f.valor} value={f.valor}>{f.rotulo}</option>
                          ))}
                        </select>
                        <input
                          type="date"
                          aria-label={`Data da baixa da parcela ${p.numero}`}
                          max={hojeIso()}
                          value={baixa.dataPagamento}
                          onChange={(e) => setBaixa({ ...baixa, dataPagamento: e.target.value })}
                        />
                        {erroBaixa && <span className="campo-erro">{erroBaixa}</span>}
                        <div className="botoes">
                          <button type="button" className="btn" onClick={() => setParcelaEmBaixa(null)}>
                            Cancelar
                          </button>
                          <button type="submit" className="btn primario" disabled={enviando}>
                            Confirmar
                          </button>
                        </div>
                      </form>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>
    </section>
  );
}
