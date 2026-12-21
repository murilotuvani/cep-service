package br.com.cep.service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Projections;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;

/**
 * Lê a collection {@code cep}, em que o {@code _id} é o próprio CEP com 8 dígitos.
 * Na resposta o {@code _id} vira {@code cep} e os campos de origem não são devolvidos.
 */
@Repository
public class CepRepository {

    private static final Bson PROJECTION = Projections.exclude("origemNome", "origemId");

    private final MongoCollection<Document> collection;

    public CepRepository(MongoClient client,
                         @Value("${cep.database}") String database,
                         @Value("${cep.collection}") String collection) {
        this.collection = client.getDatabase(database).getCollection(collection);
    }

    public Optional<Document> findByCep(String cep) {
        return Optional.ofNullable(collection.find(Filters.eq("_id", cep)).projection(PROJECTION).first())
                .map(CepRepository::toResponse);
    }

    /** Coloca {@code cep} no lugar de {@code _id}, mantendo a ordem dos demais campos. */
    static Document toResponse(Document source) {
        Document response = new Document("cep", source.get("_id"));
        for (Map.Entry<String, Object> field : source.entrySet()) {
            switch (field.getKey()) {
                case "_id", "origemNome", "origemId" -> { }
                default -> response.append(field.getKey(), field.getValue());
            }
        }
        return response;
    }
}
