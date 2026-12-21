package br.com.cep.ingestion.parser;

import org.bson.Document;

/**
 * Linha convertida em documento.
 *
 * @param operation operação a aplicar
 * @param id        valor do _id (valor da chave simples ou documento com os campos da chave composta)
 * @param document  documento completo, já com o _id
 */
public record ParsedRecord(Operation operation, Object id, Document document) {
}
