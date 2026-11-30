package br.ufu.pds.dentista.documento;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * US07 - Dados do consultório e do dentista responsável, lidos do application.properties.
 * O sistema ainda não tem cadastro de dentistas nem login, então o responsável
 * pelos documentos é configurado aqui. Os valores padrão permitem subir a aplicação
 * (e os testes) mesmo sem as propriedades.
 */
@Component
public class DadosConsultorio {

    private final String clinicaNome;
    private final String endereco;
    private final String cidade;
    private final String telefone;
    private final String dentistaNome;
    private final String dentistaCro;

    public DadosConsultorio(
            @Value("${odontogest.clinica.nome:OdontoGest}") String clinicaNome,
            @Value("${odontogest.clinica.endereco:}") String endereco,
            @Value("${odontogest.clinica.cidade:}") String cidade,
            @Value("${odontogest.clinica.telefone:}") String telefone,
            @Value("${odontogest.dentista.nome:Dentista responsável}") String dentistaNome,
            @Value("${odontogest.dentista.cro:CRO não configurado}") String dentistaCro) {
        this.clinicaNome = clinicaNome;
        this.endereco = endereco;
        this.cidade = cidade;
        this.telefone = telefone;
        this.dentistaNome = dentistaNome;
        this.dentistaCro = dentistaCro;
    }

    public String getClinicaNome() { return clinicaNome; }
    public String getEndereco() { return endereco; }
    public String getCidade() { return cidade; }
    public String getTelefone() { return telefone; }
    public String getDentistaNome() { return dentistaNome; }
    public String getDentistaCro() { return dentistaCro; }
}
