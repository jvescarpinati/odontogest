package br.ufu.pds.dentista.documento;

/**
 * US07 - Modelos de documento pré-configurados.
 * O texto padrão usa marcadores que são preenchidos com os dados do paciente
 * e da consulta: {paciente}, {cpf}, {data}, {horaInicio}, {horaFim}.
 * O dentista pode editar o texto antes de emitir.
 */
public enum ModeloDocumento {

    ATESTADO_COMPARECIMENTO(
            "Atestado de comparecimento",
            1,
            """
            Atesto, para os devidos fins, que {paciente}, portador(a) do CPF {cpf}, \
            esteve em atendimento odontológico neste consultório no dia {data}, \
            no período das {horaInicio} às {horaFim}.

            O(A) paciente deverá permanecer afastado(a) de suas atividades por ____ dia(s).
            """),

    RECEITA_SIMPLES(
            "Receita simples",
            1,
            """
            Uso oral

            1. Nome do medicamento, concentração .................... quantidade
               Tomar 1 comprimido de ___ em ___ horas, por ___ dias.

            2. Nome do medicamento, concentração .................... quantidade
               Tomar 1 comprimido de ___ em ___ horas, se houver dor.
            """),

    RECEITA_CONTROLE_ESPECIAL(
            "Receita de controle especial",
            2, // 1ª via retida na farmácia, 2ª via do paciente
            """
            Uso oral

            1. Nome do medicamento, concentração .................... quantidade (por extenso)
               Tomar 1 comprimido de ___ em ___ horas, por ___ dias.
            """),

    ORIENTACOES_POS_OPERATORIAS(
            "Orientações pós-operatórias",
            1,
            """
            Orientações para {paciente} após o procedimento realizado em {data}:

            1. Mantenha a gaze no local por 30 minutos, mordendo com firmeza.
            2. Nas primeiras 24 horas, não faça bochechos, não cuspa e não use canudo.
            3. Aplique compressas frias no rosto (20 minutos sim, 20 minutos não) no primeiro dia.
            4. Prefira alimentos frios ou mornos e pastosos nos primeiros dias.
            5. Não fume e não consuma bebidas alcoólicas durante a recuperação.
            6. Escove os dentes normalmente, com cuidado na região operada.
            7. Tome os medicamentos receitados nos horários indicados.

            Em caso de sangramento intenso, febre ou inchaço que aumente após 3 dias, \
            entre em contato com o consultório.
            """);

    private final String nome;
    private final int vias;
    private final String textoPadrao;

    ModeloDocumento(String nome, int vias, String textoPadrao) {
        this.nome = nome;
        this.vias = vias;
        this.textoPadrao = textoPadrao.strip();
    }

    public String getNome() { return nome; }
    public int getVias() { return vias; }
    public String getTextoPadrao() { return textoPadrao; }

    /** Receitas de controle especial exigem identificação do comprador e do fornecedor. */
    public boolean isControleEspecial() { return this == RECEITA_CONTROLE_ESPECIAL; }
}
