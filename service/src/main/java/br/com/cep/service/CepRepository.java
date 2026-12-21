package br.com.cep.service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Filters;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Lê a collection {@code cep}, em que o {@code _id} é o próprio CEP com 8 dígitos. */
@Repository
public class CepRepository {

    private final MongoCollection<Document> collection;

    public CepRepository(MongoClient client,
                         @Value("${cep.database}") String database,
                         @Value("${cep.collection}") String collection) {
        this.collection = client.getDatabase(database).getCollection(collection);
    }

    public Optional<Document> findByCep(String cep) {
        return Optional.ofNullable(collection.find(Filters.eq("_id", cep)).first());
    }
}
