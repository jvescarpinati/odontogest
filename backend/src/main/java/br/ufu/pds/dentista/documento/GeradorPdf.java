package br.ufu.pds.dentista.documento;

import br.ufu.pds.dentista.paciente.Paciente;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * US07 - Monta o PDF de um documento emitido, pronto para impressão (A4).
 *
 * Layout de cada via:
 *  cabeçalho do consultório e do dentista (nome e CRO) → título do documento →
 *  identificação do paciente (nome e CPF, vindos do cadastro) → texto →
 *  local e data → linha de assinatura com nome e CRO.
 * A receita de controle especial sai em duas vias (farmácia e paciente),
 * com os campos de identificação do comprador e do fornecedor.
 */
@Component
public class GeradorPdf {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA_EXTENSO = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", PT_BR);
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", PT_BR);

    private static final Color AZUL = new Color(0x1a, 0x4f, 0x9c);
    private static final Color CINZA = new Color(0x66, 0x70, 0x85);

    private static final Font CLINICA = new Font(Font.HELVETICA, 14, Font.BOLD, AZUL);
    private static final Font CABECALHO = new Font(Font.HELVETICA, 9, Font.NORMAL, CINZA);
    private static final Font TITULO = new Font(Font.HELVETICA, 15, Font.BOLD);
    private static final Font VIA = new Font(Font.HELVETICA, 9, Font.BOLD, CINZA);
    private static final Font ROTULO = new Font(Font.HELVETICA, 10, Font.BOLD);
    private static final Font TEXTO = new Font(Font.HELVETICA, 11, Font.NORMAL);
    private static final Font PEQUENO = new Font(Font.HELVETICA, 9, Font.NORMAL);

    private final DadosConsultorio consultorio;

    public GeradorPdf(DadosConsultorio consultorio) {
        this.consultorio = consultorio;
    }

    public byte[] gerar(DocumentoEmitido doc) {
        ModeloDocumento modelo = doc.getModelo();
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        Document pdf = new Document(PageSize.A4, 56, 56, 48, 48);
        try {
            PdfWriter.getInstance(pdf, saida);
            pdf.addTitle(modelo.getNome() + " - " + doc.getPaciente().getNome());
            pdf.addAuthor(doc.getDentistaNome() + " (" + doc.getDentistaCro() + ")");
            pdf.addCreator("OdontoGest");
            pdf.open();

            for (int via = 1; via <= modelo.getVias(); via++) {
                if (via > 1) pdf.newPage();
                escreverVia(pdf, doc, via);
            }
        } catch (DocumentException e) {
            throw new IllegalStateException("Falha ao gerar o PDF do documento", e);
        } finally {
            if (pdf.isOpen()) pdf.close();
        }
        return saida.toByteArray();
    }

    private void escreverVia(Document pdf, DocumentoEmitido doc, int via) throws DocumentException {
        ModeloDocumento modelo = doc.getModelo();
        Paciente paciente = doc.getPaciente();

        // Cabeçalho do consultório
        pdf.add(new Paragraph(consultorio.getClinicaNome(), CLINICA));
        pdf.add(new Paragraph(doc.getDentistaNome() + "  ·  " + doc.getDentistaCro(), ROTULO));
        String contato = juntar(consultorio.getEndereco(), consultorio.getCidade(), consultorio.getTelefone());
        if (!contato.isEmpty()) pdf.add(new Paragraph(contato, CABECALHO));
        pdf.add(linha());

        if (modelo.getVias() > 1) {
            Paragraph rotuloVia = new Paragraph(via == 1 ? "1ª via — Farmácia" : "2ª via — Paciente", VIA);
            rotuloVia.setAlignment(Element.ALIGN_RIGHT);
            pdf.add(rotuloVia);
        }

        Paragraph titulo = new Paragraph(modelo.getNome().toUpperCase(PT_BR), TITULO);
        titulo.setAlignment(Element.ALIGN_CENTER);
        titulo.setSpacingBefore(14);
        titulo.setSpacingAfter(16);
        pdf.add(titulo);

        // Identificação do paciente: sempre do cadastro, nunca do texto editável
        pdf.add(campo("Paciente: ", paciente.getNome()));
        pdf.add(campo("CPF: ", formatarCpf(paciente.getCpf())));
        if (modelo.isControleEspecial()) {
            pdf.add(campo("Endereço: ", paciente.getEndereco() != null ? paciente.getEndereco() : "________________________________"));
        }
        if (doc.getAgendamento() != null) {
            pdf.add(campo("Consulta: ", doc.getAgendamento().getDataHoraInicio().format(DATA_HORA)));
        }

        // Corpo do documento, preservando as quebras de linha digitadas
        Paragraph corpo = new Paragraph();
        corpo.setSpacingBefore(18);
        corpo.setLeading(16);
        String[] linhas = doc.getTexto().replace("\r\n", "\n").split("\n", -1);
        for (int i = 0; i < linhas.length; i++) {
            corpo.add(new Chunk(linhas[i], TEXTO));
            if (i < linhas.length - 1) corpo.add(Chunk.NEWLINE);
        }
        pdf.add(corpo);

        // Local, data e assinatura
        String data = doc.getEmitidoEm().toLocalDate().format(DATA_EXTENSO);
        Paragraph localData = new Paragraph(
                consultorio.getCidade().isBlank() ? data : consultorio.getCidade() + ", " + data, TEXTO);
        localData.setAlignment(Element.ALIGN_RIGHT);
        localData.setSpacingBefore(28);
        pdf.add(localData);

        Paragraph assinatura = new Paragraph();
        assinatura.setAlignment(Element.ALIGN_CENTER);
        assinatura.setSpacingBefore(40);
        assinatura.add(new Chunk("_____________________________________", TEXTO));
        assinatura.add(Chunk.NEWLINE);
        assinatura.add(new Chunk(doc.getDentistaNome(), ROTULO));
        assinatura.add(Chunk.NEWLINE);
        assinatura.add(new Chunk(doc.getDentistaCro(), PEQUENO));
        pdf.add(assinatura);

        if (modelo.isControleEspecial()) {
            pdf.add(quadroControleEspecial());
        }
    }

    /** Campos exigidos na receita de controle especial (preenchidos à mão na farmácia). */
    private PdfPTable quadroControleEspecial() {
        PdfPTable tabela = new PdfPTable(2);
        tabela.setWidthPercentage(100);
        tabela.setSpacingBefore(28);
        tabela.addCell(quadro("IDENTIFICAÇÃO DO COMPRADOR",
                "Nome:", "RG:", "Endereço:", "Cidade/UF:", "Telefone:"));
        tabela.addCell(quadro("IDENTIFICAÇÃO DO FORNECEDOR",
                "Assinatura do farmacêutico:", "", "Data:", "", ""));
        return tabela;
    }

    private PdfPCell quadro(String titulo, String... linhas) {
        Phrase conteudo = new Phrase();
        conteudo.add(new Chunk(titulo, ROTULO));
        for (String l : linhas) {
            conteudo.add(Chunk.NEWLINE);
            conteudo.add(new Chunk(l + " ______________________", PEQUENO));
        }
        PdfPCell celula = new PdfPCell(conteudo);
        celula.setPadding(8);
        celula.setLeading(0, 1.6f);
        celula.setBorderColor(CINZA);
        return celula;
    }

    private static Paragraph campo(String rotulo, String valor) {
        Paragraph p = new Paragraph();
        p.add(new Chunk(rotulo, ROTULO));
        p.add(new Chunk(valor, TEXTO));
        return p;
    }

    private static Paragraph linha() {
        Paragraph p = new Paragraph();
        p.add(new Chunk(new LineSeparator(1f, 100f, CINZA, Element.ALIGN_CENTER, -4f)));
        return p;
    }

    private static String juntar(String... partes) {
        StringBuilder sb = new StringBuilder();
        for (String parte : partes) {
            if (parte == null || parte.isBlank()) continue;
            if (sb.length() > 0) sb.append("  ·  ");
            sb.append(parte);
        }
        return sb.toString();
    }

    /** "52998224725" -> "529.982.247-25" */
    static String formatarCpf(String cpf) {
        if (cpf == null || cpf.length() != 11) return cpf;
        return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
    }
}
