package br.com.cep.ingestion.cep;

import java.util.Map;

import org.bson.Document;

/**
 * Converte os registros das collections do eDNE em documentos da collection {@code cep}: um
 * documento plano (sem campos embutidos), com o CEP como _id e os dados de localidade, bairro e
 * logradouro já resolvidos.
 */
public final class CepDocuments {

    private final Map<Integer, Document> localidades;
    private final Map<Integer, Document> bairros;
    private final Map<Integer, Document> logradouros;

    /**
     * @param localidades registros de {@code log_localidade} por {@code loc_nu}
     * @param bairros     registros de {@code log_bairro} por {@code bai_nu}
     * @param logradouros registros de {@code log_logradouro} por {@code log_nu}; basta conter os
     *                    referenciados por grandes usuários e unidades operacionais
     */
    public CepDocuments(Map<Integer, Document> localidades, Map<Integer, Document> bairros,
                        Map<Integer, Document> logradouros) {
        this.localidades = localidades;
        this.bairros = bairros;
        this.logradouros = logradouros;
    }

    /** Documento da collection {@code cep} para um registro da collection de origem do tipo. */
    public Document build(CepType type, Document src) {
        var cep = new Document("_id", src.getString("cep"))
                .append("tipo", type.name())
                .append("uf", src.getString("ufe_sg"));
        appendLocalidade(cep, src.getInteger("loc_nu"), type == CepType.LOCALIDADE);

        switch (type) {
            case LOGRADOURO -> {
                appendBairro(cep, src.getInteger("bai_nu_ini"));
                appendLogradouro(cep, src);
                appendOrigem(cep, "log_logradouro", src.get("log_nu"));
            }
            case LOCALIDADE -> appendOrigem(cep, "log_localidade", src.get("loc_nu"));
            case GRANDE_USUARIO -> {
                appendBairro(cep, src.getInteger("bai_nu"));
                appendReferencedLogradouro(cep, src.getInteger("log_nu"));
                cep.append("nome", src.getString("gru_no"))
                        .append("nomeAbrev", src.getString("gru_no_abrev"))
                        .append("endereco", src.getString("gru_endereco"));
                appendOrigem(cep, "log_grande_usuario", src.get("gru_nu"));
            }
            case UNIDADE_OPERACIONAL -> {
                appendBairro(cep, src.getInteger("bai_nu"));
                appendReferencedLogradouro(cep, src.getInteger("log_nu"));
                cep.append("nome", src.getString("uop_no"))
                        .append("nomeAbrev", src.getString("uop_no_abrev"))
                        .append("endereco", src.getString("uop_endereco"))
                        .append("caixaPostal", flag(src.getString("uop_in_cp")));
                appendOrigem(cep, "log_unid_oper", src.get("uop_nu"));
            }
            case CAIXA_POSTAL_COMUNITARIA -> {
                cep.append("nome", src.getString("cpc_no"))
                        .append("endereco", src.getString("cpc_endereco"));
                appendOrigem(cep, "log_cpc", src.get("cpc_nu"));
            }
        }
        return compact(cep);
    }

    /** Remove os campos nulos (opcionais ausentes ou referências não encontradas). */
    static Document compact(Document document) {
        document.values().removeIf(v -> v == null);
        return document;
    }

    /**
     * @param withSituation inclui {@code locSituacao} (LOC_IN_SIT: 0 = não codificada por logradouro,
     *                      1 = codificada por logradouro, 2 = distrito/povoado inserido na codificação,
     *                      3 = em fase de codificação)
     */
    private void appendLocalidade(Document cep, Integer locNu, boolean withSituation) {
        cep.append("locNu", locNu);
        Document loc = locNu == null ? null : localidades.get(locNu);
        if (loc != null) {
            cep.append("locNome", loc.getString("loc_no"))
                    .append("locNomeAbrev", loc.getString("loc_no_abrev"))
                    .append("locTipo", loc.getString("loc_in_tipo_loc"));
            if (withSituation) {
                cep.append("locSituacao", loc.getString("loc_in_sit"));
            }
        }
    }

    private void appendBairro(Document cep, Integer baiNu) {
        cep.append("baiNu", baiNu);
        Document bai = baiNu == null ? null : bairros.get(baiNu);
        if (bai != null) {
            cep.append("bairroNome", bai.getString("bai_no"))
                    .append("bairroNomeAbrev", bai.getString("bai_no_abrev"));
        }
    }

    private void appendReferencedLogradouro(Document cep, Integer logNu) {
        Document log = logNu == null ? null : logradouros.get(logNu);
        if (log != null) {
            appendLogradouro(cep, log);
        } else {
            cep.append("logNu", logNu);
        }
    }

    private static void appendLogradouro(Document cep, Document log) {
        cep.append("logNu", log.get("log_nu"))
                .append("logTipo", log.getString("tlo_tx"))
                .append("logNome", log.getString("log_no"))
                .append("logNomeAbrev", log.getString("log_no_abrev"))
                .append("logComplemento", log.getString("log_complemento"))
                .append("logUsaTipo", flag(log.getString("log_sta_tlo")));
    }

    private static void appendOrigem(Document cep, String collection, Object id) {
        cep.append("origemNome", collection).append("origemId", id);
    }

    private static Boolean flag(String value) {
        return value == null ? null : "S".equalsIgnoreCase(value);
    }
}
