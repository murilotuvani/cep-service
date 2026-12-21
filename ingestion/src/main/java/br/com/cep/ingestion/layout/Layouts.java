package br.com.cep.ingestion.layout;

import static br.com.cep.ingestion.layout.Field.number;
import static br.com.cep.ingestion.layout.Field.text;
import static br.com.cep.ingestion.layout.Table.OPERATION;
import static br.com.cep.ingestion.layout.Table.PREVIOUS_CEP;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Leiautes dos arquivos delimitados por "@" do eDNE Básico
 * (Leiautes_delimitador.doc e Leiautes_Delta_delimitador.doc).
 *
 * <p>A ordem da lista é a ordem de processamento.
 */
public final class Layouts {

    private Layouts() {
    }

    public static final List<Table> TABLES = List.of(
            table("ect_pais", "ECT_PAIS.TXT", null,
                    List.of(text("pai_sg"), text("pai_sg_alternativa"), text("pai_no_portugues"),
                            text("pai_no_ingles"), text("pai_no_frances"), text("pai_abreviatura")),
                    List.of("pai_sg"),
                    List.of()),

            withDelta("log_faixa_uf", "LOG_FAIXA_UF.TXT", "DELTA_LOG_FAIXA_UF.TXT",
                    List.of(text("ufe_sg"), text("ufe_cep_ini"), text("ufe_cep_fim")),
                    List.of("ufe_sg", "ufe_cep_ini"),
                    List.of(List.of("ufe_cep_ini"))),

            withDelta("log_localidade", "LOG_LOCALIDADE.TXT", "DELTA_LOG_LOCALIDADE.TXT",
                    List.of(number("loc_nu"), text("ufe_sg"), text("loc_no"), text("cep"),
                            text("loc_in_sit"), text("loc_in_tipo_loc"), number("loc_nu_sub"),
                            text("loc_no_abrev"), text("mun_nu")),
                    List.of("loc_nu"),
                    List.of(List.of("cep"), List.of("ufe_sg", "loc_no"), List.of("mun_nu")),
                    PREVIOUS_CEP),

            table("log_var_loc", "LOG_VAR_LOC.TXT", null,
                    List.of(number("loc_nu"), number("val_nu"), text("val_tx")),
                    List.of("loc_nu", "val_nu"),
                    List.of(List.of("loc_nu"))),

            // No delta a operação vem antes do tipo de faixa.
            new Table("log_faixa_localidade", exact("LOG_FAIXA_LOCALIDADE.TXT"), "DELTA_LOG_FAIXA_LOC.TXT",
                    List.of(number("loc_nu"), text("loc_cep_ini"), text("loc_cep_fim"), text("loc_tipo_faixa")),
                    List.of("loc_nu", "loc_cep_ini", "loc_tipo_faixa"),
                    List.of("loc_nu", "loc_cep_ini", "loc_cep_fim", OPERATION, "loc_tipo_faixa"),
                    List.of(List.of("loc_nu"), List.of("loc_cep_ini"))),

            withDelta("log_bairro", "LOG_BAIRRO.TXT", "DELTA_LOG_BAIRRO.TXT",
                    List.of(number("bai_nu"), text("ufe_sg"), number("loc_nu"), text("bai_no"), text("bai_no_abrev")),
                    List.of("bai_nu"),
                    List.of(List.of("loc_nu"))),

            table("log_var_bai", "LOG_VAR_BAI.TXT", null,
                    List.of(number("bai_nu"), number("vdb_nu"), text("vdb_tx")),
                    List.of("bai_nu", "vdb_nu"),
                    List.of(List.of("bai_nu"))),

            withDelta("log_faixa_bairro", "LOG_FAIXA_BAIRRO.TXT", "DELTA_LOG_FAIXA_BAI.TXT",
                    List.of(number("bai_nu"), text("fcb_cep_ini"), text("fcb_cep_fim")),
                    List.of("bai_nu", "fcb_cep_ini"),
                    List.of(List.of("bai_nu"), List.of("fcb_cep_ini"))),

            withDelta("log_cpc", "LOG_CPC.TXT", "DELTA_LOG_CPC.TXT",
                    List.of(number("cpc_nu"), text("ufe_sg"), number("loc_nu"), text("cpc_no"),
                            text("cpc_endereco"), text("cep")),
                    List.of("cpc_nu"),
                    List.of(List.of("cep"), List.of("loc_nu")),
                    PREVIOUS_CEP),

            withDelta("log_faixa_cpc", "LOG_FAIXA_CPC.TXT", "DELTA_LOG_FAIXA_CPC.TXT",
                    List.of(number("cpc_nu"), text("cpc_inicial"), text("cpc_final")),
                    List.of("cpc_nu", "cpc_inicial"),
                    List.of(List.of("cpc_nu"))),

            // No base existe um arquivo por UF (LOG_LOGRADOURO_XX.TXT); todos vão para a mesma collection.
            new Table("log_logradouro", Pattern.compile("LOG_LOGRADOURO_[A-Z]{2}\\.TXT"), "DELTA_LOG_LOGRADOURO.TXT",
                    List.of(number("log_nu"), text("ufe_sg"), number("loc_nu"), number("bai_nu_ini"),
                            number("bai_nu_fim"), text("log_no"), text("log_complemento"), text("cep"),
                            text("tlo_tx"), text("log_sta_tlo"), text("log_no_abrev")),
                    List.of("log_nu"),
                    deltaColumns(List.of("log_nu", "ufe_sg", "loc_nu", "bai_nu_ini", "bai_nu_fim", "log_no",
                            "log_complemento", "cep", "tlo_tx", "log_sta_tlo", "log_no_abrev"), PREVIOUS_CEP),
                    List.of(List.of("cep"), List.of("loc_nu"), List.of("bai_nu_ini"))),

            table("log_var_log", "LOG_VAR_LOG.TXT", null,
                    List.of(number("log_nu"), number("vlo_nu"), text("tlo_tx"), text("vlo_tx")),
                    List.of("log_nu", "vlo_nu"),
                    List.of(List.of("log_nu"))),

            withDelta("log_num_sec", "LOG_NUM_SEC.TXT", "DELTA_LOG_NUM_SEC.TXT",
                    List.of(number("log_nu"), text("sec_nu_ini"), text("sec_nu_fim"), text("sec_in_lado")),
                    List.of("log_nu"),
                    List.of()),

            withDelta("log_grande_usuario", "LOG_GRANDE_USUARIO.TXT", "DELTA_LOG_GRANDE_USUARIO.TXT",
                    List.of(number("gru_nu"), text("ufe_sg"), number("loc_nu"), number("bai_nu"), number("log_nu"),
                            text("gru_no"), text("gru_endereco"), text("cep"), text("gru_no_abrev")),
                    List.of("gru_nu"),
                    List.of(List.of("cep"), List.of("loc_nu")),
                    PREVIOUS_CEP),

            withDelta("log_unid_oper", "LOG_UNID_OPER.TXT", "DELTA_LOG_UNID_OPER.TXT",
                    List.of(number("uop_nu"), text("ufe_sg"), number("loc_nu"), number("bai_nu"), number("log_nu"),
                            text("uop_no"), text("uop_endereco"), text("cep"), text("uop_in_cp"),
                            text("uop_no_abrev")),
                    List.of("uop_nu"),
                    List.of(List.of("cep"), List.of("loc_nu")),
                    PREVIOUS_CEP),

            withDelta("log_faixa_uop", "LOG_FAIXA_UOP.TXT", "DELTA_LOG_FAIXA_UOP.TXT",
                    List.of(number("uop_nu"), number("fnc_inicial"), number("fnc_final")),
                    List.of("uop_nu", "fnc_inicial"),
                    List.of(List.of("uop_nu"))));

    public static Optional<Table> forBaseFile(String fileName) {
        return TABLES.stream().filter(t -> t.matchesBaseFile(fileName)).findFirst();
    }

    public static Optional<Table> forDeltaFile(String fileName) {
        return TABLES.stream().filter(t -> fileName.equals(t.deltaFile())).findFirst();
    }

    private static Table table(String collection, String baseFile, String deltaFile, List<Field> fields,
                               List<String> keys, List<List<String>> indexes) {
        return new Table(collection, exact(baseFile), deltaFile, fields, keys, null, indexes);
    }

    /** Tabela cujo delta tem as colunas do base, seguidas da operação e, opcionalmente, do CEP anterior. */
    private static Table withDelta(String collection, String baseFile, String deltaFile, List<Field> fields,
                                   List<String> keys, List<List<String>> indexes, String... trailing) {
        var columns = deltaColumns(fields.stream().map(Field::name).toList(), trailing);
        return new Table(collection, exact(baseFile), deltaFile, fields, keys, columns, indexes);
    }

    private static List<String> deltaColumns(List<String> baseColumns, String... trailing) {
        var columns = new ArrayList<>(baseColumns);
        columns.add(OPERATION);
        columns.addAll(List.of(trailing));
        return columns;
    }

    private static Pattern exact(String fileName) {
        return Pattern.compile(Pattern.quote(fileName));
    }
}
