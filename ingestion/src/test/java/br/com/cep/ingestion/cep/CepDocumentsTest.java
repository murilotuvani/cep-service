package br.com.cep.ingestion.cep;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.bson.Document;
import org.junit.jupiter.api.Test;

class CepDocumentsTest {

    private static final Document VOTUPORANGA = new Document("_id", 9789).append("loc_nu", 9789)
            .append("ufe_sg", "SP").append("loc_no", "Votuporanga").append("loc_no_abrev", "Votuporanga")
            .append("loc_in_sit", "1").append("loc_in_tipo_loc", "M").append("mun_nu", "3557105");
    private static final Document DISTRITO = new Document("_id", 100).append("loc_nu", 100)
            .append("ufe_sg", "SP").append("loc_no", "Distrito X").append("cep", "15519000")
            .append("loc_in_sit", "0").append("loc_in_tipo_loc", "D").append("loc_nu_sub", 9789);
    private static final Document THUI_SEBA = new Document("_id", 118503).append("bai_nu", 118503)
            .append("bai_no", "Conjunto Habitacional Thui Seba").append("bai_no_abrev", "Cj Hab Thui Seba");
    private static final Document DIVINA = new Document("_id", 1769046).append("log_nu", 1769046)
            .append("ufe_sg", "SP").append("loc_nu", 9789).append("bai_nu_ini", 118503)
            .append("log_no", "Divina Jesus de Paula").append("cep", "15506602").append("tlo_tx", "Rua")
            .append("log_sta_tlo", "S").append("log_no_abrev", "R Divina J de Paula");

    private final CepDocuments documents = new CepDocuments(Map.of(9789, VOTUPORANGA, 100, DISTRITO),
            Map.of(118503, THUI_SEBA), Map.of(1769046, DIVINA));

    @Test
    void logradouroIsFlat() {
        var cep = documents.build(CepType.LOGRADOURO, DIVINA);

        var expected = new Document("_id", "15506602")
                .append("tipo", "LOGRADOURO")
                .append("uf", "SP")
                .append("locNu", 9789)
                .append("locNome", "Votuporanga")
                .append("locNomeAbrev", "Votuporanga")
                .append("locTipo", "M")
                .append("baiNu", 118503)
                .append("bairroNome", "Conjunto Habitacional Thui Seba")
                .append("bairroNomeAbrev", "Cj Hab Thui Seba")
                .append("logNu", 1769046)
                .append("logTipo", "Rua")
                .append("logNome", "Divina Jesus de Paula")
                .append("logNomeAbrev", "R Divina J de Paula")
                .append("logUsaTipo", true)
                .append("origemNome", "log_logradouro")
                .append("origemId", 1769046);
        assertEquals(expected, cep);
        assertEquals(expected.keySet().stream().toList(), cep.keySet().stream().toList());
    }

    @Test
    void localidadeHasSituation() {
        var cep = documents.build(CepType.LOCALIDADE, DISTRITO);

        assertEquals("15519000", cep.get("_id"));
        assertEquals("D", cep.get("locTipo"));
        assertEquals("0", cep.get("locSituacao"));
        assertFalse(cep.containsKey("baiNu"));
        assertEquals("log_localidade", cep.get("origemNome"));
    }

    @Test
    void onlyLocalidadeHasSituation() {
        assertFalse(documents.build(CepType.LOGRADOURO, DIVINA).containsKey("locSituacao"));
    }

    @Test
    void unidadeOperacionalWithReferencedLogradouro() {
        var uop = new Document("uop_nu", 1).append("ufe_sg", "SP").append("loc_nu", 9789).append("bai_nu", 118503)
                .append("log_nu", 1769046).append("uop_no", "AC Thui Seba").append("uop_endereco", "Rua Divina, 1")
                .append("cep", "15506970").append("uop_in_cp", "N");

        var cep = documents.build(CepType.UNIDADE_OPERACIONAL, uop);

        assertEquals("AC Thui Seba", cep.get("nome"));
        assertEquals("Rua Divina, 1", cep.get("endereco"));
        assertEquals(false, cep.get("caixaPostal"));
        assertEquals("Divina Jesus de Paula", cep.get("logNome"));
        assertFalse(cep.containsKey("nomeAbrev"));
        assertTrue(cep.values().stream().noneMatch(v -> v instanceof Document));
    }

    @Test
    void missingReferencesKeepOnlyTheKey() {
        var cpc = new Document("cpc_nu", 7).append("ufe_sg", "AL").append("loc_nu", 999).append("cpc_no", "CPC")
                .append("cpc_endereco", "Rua A").append("cep", "57100990");

        var cep = documents.build(CepType.CAIXA_POSTAL_COMUNITARIA, cpc);

        assertEquals(999, cep.get("locNu"));
        assertFalse(cep.containsKey("locNome"));
        assertEquals("CPC", cep.get("nome"));
        assertEquals(7, cep.get("origemId"));
    }
}
