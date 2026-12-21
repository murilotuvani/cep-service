package br.com.cep.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CepRepositoryTest {

    @Test
    void trocaIdPorCepERemoveOrigem() {
        Document source = new Document("_id", "29230000")
                .append("tipo", "LOCALIDADE")
                .append("uf", "ES")
                .append("locNu", 1810)
                .append("origemNome", "log_localidade")
                .append("origemId", 1810);

        Document response = CepRepository.toResponse(source);

        assertEquals(List.of("cep", "tipo", "uf", "locNu"), List.copyOf(response.keySet()));
        assertEquals("29230000", response.getString("cep"));
        assertEquals(1810, response.getInteger("locNu"));
    }
}
