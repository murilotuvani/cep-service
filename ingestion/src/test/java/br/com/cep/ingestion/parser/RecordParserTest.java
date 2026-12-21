package br.com.cep.ingestion.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.com.cep.ingestion.layout.Layouts;
import br.com.cep.ingestion.layout.Table;

import org.bson.Document;
import org.junit.jupiter.api.Test;

class RecordParserTest {

    private static Table table(String collection) {
        return Layouts.TABLES.stream().filter(t -> t.collection().equals(collection)).findFirst().orElseThrow();
    }

    @Test
    void baseLineBecomesDocumentWithoutEmptyFields() {
        var parsed = RecordParser.forBase(table("log_localidade"))
                .parse("22@AC@Xapuri@69930000@0@M@@Xapuri@1200708");

        assertEquals(Operation.INS, parsed.operation());
        assertEquals(22, parsed.id());
        assertEquals(22, parsed.document().get("_id"));
        assertEquals("69930000", parsed.document().get("cep"));
        assertEquals("1200708", parsed.document().get("mun_nu"));
        assertFalse(parsed.document().containsKey("loc_nu_sub"));
    }

    @Test
    void cepKeepsLeadingZeros() {
        var parsed = RecordParser.forDelta(table("log_faixa_localidade")).parse("9113@06800001@06849999@DEL@T");

        assertEquals(Operation.DEL, parsed.operation());
        assertEquals(new Document("loc_nu", 9113).append("loc_cep_ini", "06800001").append("loc_tipo_faixa", "T"),
                parsed.id());
        assertEquals("06849999", parsed.document().get("loc_cep_fim"));
    }

    @Test
    void deltaDropsOperationAndPreviousCep() {
        var parsed = RecordParser.forDelta(table("log_logradouro"))
                .parse("1577808@SC@8539@105454@@Paulo Abraão Schmitz@@89128808@Rua@S@R Paulo A Schmitz@UPD@89128000");

        assertEquals(Operation.UPD, parsed.operation());
        assertEquals(1577808, parsed.id());
        assertEquals("Paulo Abraão Schmitz", parsed.document().get("log_no"));
        assertFalse(parsed.document().containsKey("bai_nu_fim"));
        assertFalse(parsed.document().keySet().stream().anyMatch(k -> k.startsWith("#")));
        assertEquals(10, parsed.document().size());
    }

    @Test
    void trailingSeparatorIsAccepted() {
        var parsed = RecordParser.forBase(table("ect_pais")).parse("AF@AFG@Afeganistão@Afghanistan@Afghanistan@");
        assertEquals("AF", parsed.id());
    }

    @Test
    void invalidLinesAreRejected() {
        var bairro = RecordParser.forDelta(table("log_bairro"));
        assertThrows(IllegalArgumentException.class, () -> bairro.parse("1@SP@2@Centro@Ctr@XXX"));
        assertThrows(IllegalArgumentException.class, () -> bairro.parse("1@SP@2@Centro"));
        assertThrows(IllegalArgumentException.class, () -> bairro.parse("@SP@2@Centro@Ctr@INS"));
        assertThrows(IllegalArgumentException.class, () -> bairro.parse("x@SP@2@Centro@Ctr@INS"));
        assertThrows(IllegalArgumentException.class, () -> bairro.parse("1@SP@2@Centro@Ctr@INS@extra"));
    }

    @Test
    void logradouroFilesOfAllStatesMapToOneCollection() {
        assertEquals("log_logradouro", Layouts.forBaseFile("LOG_LOGRADOURO_SP.TXT").orElseThrow().collection());
        assertEquals("log_logradouro", Layouts.forDeltaFile("DELTA_LOG_LOGRADOURO.TXT").orElseThrow().collection());
        assertEquals("log_faixa_bairro", Layouts.forDeltaFile("DELTA_LOG_FAIXA_BAI.TXT").orElseThrow().collection());
    }
}
