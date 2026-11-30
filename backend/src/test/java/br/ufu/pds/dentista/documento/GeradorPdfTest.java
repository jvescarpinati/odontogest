package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.agendamento.Agendamento;
import br.ufu.pds.dentista.paciente.Paciente;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * US07 - Testes de formatação e integridade dos dados exportados no PDF.
 * Gera o PDF de verdade e lê o texto de volta, conferindo o que foi impresso.
 */
@DisplayName("GeradorPdf - formatação e integridade do PDF")
class GeradorPdfTest {

    private final DadosConsultorio consultorio = new DadosConsultorio(
            "Clínica Sorriso", "Rua das Flores, 100", "Uberlândia - MG", "(34) 3239-0000",
            "Dra. Ana Ribeiro", "CRO-MG 12345");

    private final GeradorPdf gerador = new GeradorPdf(consultorio);

    private final Paciente paciente = new Paciente("Maria Silva", "52998224725",
            LocalDate.of(1990, 5, 20), "34999990000", "maria@email.com", "Rua A, 123");

    private DocumentoEmitido documento(ModeloDocumento modelo, String texto, Agendamento consulta) {
        return new DocumentoEmitido(paciente, consulta, modelo, texto,
                "Dra. Ana Ribeiro", "CRO-MG 12345", LocalDateTime.of(2026, 11, 30, 10, 0));
    }

    private static String textoDaPagina(byte[] pdf, int pagina) throws Exception {
        PdfReader leitor = new PdfReader(pdf);
        try {
            return new PdfTextExtractor(leitor).getTextFromPage(pagina);
        } finally {
            leitor.close();
        }
    }

    private static int paginas(byte[] pdf) throws Exception {
        PdfReader leitor = new PdfReader(pdf);
        try {
            return leitor.getNumberOfPages();
        } finally {
            leitor.close();
        }
    }

    @Test
    void geraUmArquivoPdfValido() throws Exception {
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.RECEITA_SIMPLES, "Amoxicilina 500 mg", null));

        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        assertThat(paginas(pdf)).isEqualTo(1);
    }

    @Test
    void imprimeDadosDoPacienteEDoDentistaPreenchidosAutomaticamente() throws Exception {
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.RECEITA_SIMPLES, "Amoxicilina 500 mg", null));
        String texto = textoDaPagina(pdf, 1);

        assertThat(texto)
                .contains("Maria Silva")
                .contains("529.982.247-25")   // CPF formatado
                .contains("Dra. Ana Ribeiro")
                .contains("CRO-MG 12345")
                .contains("Clínica Sorriso")
                .contains("RECEITA SIMPLES");
    }

    @Test
    void preservaOTextoDigitadoComAcentosEQuebrasDeLinha() throws Exception {
        String prescricao = "Uso oral\n1. Dipirona 500 mg\nTomar se houver dor ou febre.";
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.RECEITA_SIMPLES, prescricao, null));
        String texto = textoDaPagina(pdf, 1);

        assertThat(texto).contains("Uso oral").contains("Dipirona 500 mg").contains("Tomar se houver dor ou febre.");
        assertThat(texto.indexOf("Uso oral")).isLessThan(texto.indexOf("Dipirona")); // ordem mantida
    }

    @Test
    void imprimeLocalEDataPorExtenso() throws Exception {
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.ORIENTACOES_POS_OPERATORIAS, "Repouso.", null));

        assertThat(textoDaPagina(pdf, 1)).contains("Uberlândia - MG, 30 de novembro de 2026");
    }

    @Test
    void mostraADataDaConsultaQuandoODocumentoEstaVinculado() throws Exception {
        Agendamento consulta = new Agendamento(paciente,
                LocalDateTime.of(2026, 11, 28, 14, 0), LocalDateTime.of(2026, 11, 28, 15, 0), null);
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.ATESTADO_COMPARECIMENTO, "Atesto.", consulta));

        assertThat(textoDaPagina(pdf, 1)).contains("28/11/2026 às 14:00");
    }

    @Test
    void receitaDeControleEspecialSaiEmDuasViasComIdentificacoes() throws Exception {
        byte[] pdf = gerador.gerar(documento(ModeloDocumento.RECEITA_CONTROLE_ESPECIAL, "Clonazepam 2 mg", null));

        assertThat(paginas(pdf)).isEqualTo(2);
        String via1 = textoDaPagina(pdf, 1);
        String via2 = textoDaPagina(pdf, 2);
        assertThat(via1).contains("1ª via").contains("Farmácia").contains("IDENTIFICAÇÃO DO COMPRADOR");
        assertThat(via2).contains("2ª via").contains("Paciente").contains("IDENTIFICAÇÃO DO FORNECEDOR");
        // As duas vias têm os mesmos dados do paciente e a mesma prescrição
        assertThat(via1).contains("Maria Silva").contains("Clonazepam 2 mg").contains("Rua A, 123");
        assertThat(via2).contains("Maria Silva").contains("Clonazepam 2 mg").contains("Rua A, 123");
    }

    @Test
    void formataCpf() {
        assertThat(GeradorPdf.formatarCpf("52998224725")).isEqualTo("529.982.247-25");
        assertThat(GeradorPdf.formatarCpf("123")).isEqualTo("123");
    }
}
