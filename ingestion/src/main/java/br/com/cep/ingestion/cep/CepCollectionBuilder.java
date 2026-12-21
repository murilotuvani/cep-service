package br.com.cep.ingestion.cep;

import com.mongodb.MongoBulkWriteException;
import com.mongodb.MongoNamespace;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.InsertManyOptions;
import com.mongodb.client.model.RenameCollectionOptions;
import com.mongodb.client.model.Sorts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.bson.Document;
import org.bson.conversions.Bson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Recria a collection {@value #COLLECTION}, um documento por CEP (_id), a partir de
 * {@code log_logradouro}, {@code log_localidade} (com as faixas de {@code log_faixa_localidade}),
 * {@code log_grande_usuario},
 * {@code log_unid_oper} e {@code log_cpc}.
 *
 * <p>A collection é montada em {@value #TEMP_COLLECTION} e só no fim substitui a anterior, de
 * modo que quem consulta nunca vê uma collection pela metade.
 *
 * <p>Se o mesmo CEP aparece mais de uma vez, fica o primeiro gravado. Os logradouros são lidos
 * primeiro e em ordem decrescente de {@code log_nu}, então entre logradouros vence o registro mais
 * recente. As localidades são gravadas por último: o CEP inicial de uma faixa que já é CEP de um
 * logradouro, grande usuário, unidade operacional ou caixa postal fica com esse registro.
 */
public final class CepCollectionBuilder {

    public static final String COLLECTION = "cep";
    static final String TEMP_COLLECTION = "cep_tmp";

    private static final Logger LOG = LoggerFactory.getLogger(CepCollectionBuilder.class);
    private static final int DUPLICATE_KEY = 11000;
    private static final int MAX_LOGGED_DUPLICATES = 10;
    private static final int IN_CHUNK = 1_000;

    private final MongoDatabase database;
    private final int batchSize;

    public CepCollectionBuilder(MongoDatabase database, int batchSize) {
        this.database = database;
        this.batchSize = batchSize;
    }

    public void rebuild() {
        LOG.info("Montando a collection {}", COLLECTION);
        var target = database.getCollection(TEMP_COLLECTION);
        target.drop();

        var documents = new CepDocuments(byId("log_localidade", Filters.empty()), byId("log_bairro", Filters.empty()),
                referencedLogradouros());

        var writer = new Writer(target, batchSize);
        copy(writer, documents, CepType.LOGRADOURO, "log_logradouro", Filters.empty(), Sorts.descending("_id"));
        copy(writer, documents, CepType.GRANDE_USUARIO, "log_grande_usuario", Filters.empty(), Sorts.ascending("_id"));
        copy(writer, documents, CepType.UNIDADE_OPERACIONAL, "log_unid_oper", Filters.empty(), Sorts.ascending("_id"));
        copy(writer, documents, CepType.CAIXA_POSTAL_COMUNITARIA, "log_cpc", Filters.empty(), Sorts.ascending("_id"));
        // Por último: o CEP de uma localidade é o mais genérico e não deve tomar o de outro tipo.
        copyLocalidades(writer, documents);

        target.createIndex(Indexes.ascending("uf", "locNome"), new IndexOptions().name("uf_locNome"));
        target.createIndex(Indexes.ascending("locNu"), new IndexOptions().name("locNu"));
        target.renameCollection(new MongoNamespace(database.getName(), COLLECTION),
                new RenameCollectionOptions().dropTarget(true));
        LOG.info("Collection {} montada: {} CEPs", COLLECTION, writer.total);
    }

    private void copy(Writer writer, CepDocuments documents, CepType type, String source, Bson filter, Bson sort) {
        long before = writer.total;
        long duplicatesBefore = writer.duplicates;
        for (Document src : database.getCollection(source).find(filter).sort(sort).batchSize(batchSize)) {
            writer.add(documents.build(type, src));
        }
        writer.flush();
        LOG.info("  {} -> {}: {} CEPs, {} duplicado(s) descartado(s)", source, COLLECTION,
                writer.total - before, writer.duplicates - duplicatesBefore);
    }

    /**
     * Um documento por CEP de cada localidade: o CEP próprio (localidades não codificadas por
     * logradouro) e o CEP inicial ({@code loc_cep_ini}) de cada faixa de {@code log_faixa_localidade}.
     * Uma localidade com várias faixas aparece uma vez para cada CEP inicial distinto.
     *
     * <p>Os CEPs próprios são gravados antes dos CEPs de faixa: quando o CEP próprio de um distrito
     * é também o CEP inicial da faixa do município, o CEP fica com o distrito.
     */
    private void copyLocalidades(Writer writer, CepDocuments documents) {
        Map<Integer, Set<String>> faixas = new HashMap<>();
        for (Document faixa : database.getCollection("log_faixa_localidade").find()
                .sort(Sorts.ascending("loc_nu", "loc_cep_ini"))) {
            faixas.computeIfAbsent(faixa.getInteger("loc_nu"), k -> new LinkedHashSet<>())
                    .add(faixa.getString("loc_cep_ini"));
        }
        var localidades = database.getCollection("log_localidade").find().sort(Sorts.ascending("_id"))
                .into(new ArrayList<>());

        long before = writer.total;
        long duplicatesBefore = writer.duplicates;
        for (Document loc : localidades) {
            if (loc.getString("cep") != null) {
                writer.add(documents.build(CepType.LOCALIDADE, loc));
            }
        }
        writer.flush();
        for (Document loc : localidades) {
            for (String cep : faixas.getOrDefault(loc.getInteger("_id"), Set.of())) {
                if (!cep.equals(loc.getString("cep"))) {
                    writer.add(documents.build(CepType.LOCALIDADE, new Document(loc).append("cep", cep)));
                }
            }
        }
        writer.flush();
        LOG.info("  log_localidade + log_faixa_localidade -> {}: {} CEPs, {} duplicado(s) descartado(s)",
                COLLECTION, writer.total - before, writer.duplicates - duplicatesBefore);
    }

    private Map<Integer, Document> byId(String collection, Bson filter) {
        var map = new HashMap<Integer, Document>();
        for (Document document : database.getCollection(collection).find(filter)) {
            map.put(document.getInteger("_id"), document);
        }
        return map;
    }

    /** Logradouros citados por grandes usuários e unidades operacionais. */
    private Map<Integer, Document> referencedLogradouros() {
        Set<Integer> ids = new HashSet<>();
        for (String source : List.of("log_grande_usuario", "log_unid_oper")) {
            database.getCollection(source).distinct("log_nu", Integer.class).into(ids);
        }
        var all = new ArrayList<>(ids);
        var map = new HashMap<Integer, Document>();
        for (int i = 0; i < all.size(); i += IN_CHUNK) {
            var chunk = all.subList(i, Math.min(i + IN_CHUNK, all.size()));
            map.putAll(byId("log_logradouro", Filters.in("_id", chunk)));
        }
        return map;
    }

    /**
     * Grava em lotes sem ordem. CEP repetido dentro do lote é descartado antes do envio, e CEP já
     * gravado em lote anterior é recusado pelo índice do _id; os dois casos contam como duplicado.
     */
    private static final class Writer {

        private final MongoCollection<Document> collection;
        private final int batchSize;
        private final List<Document> batch = new ArrayList<>();
        private final Set<Object> batchIds = new HashSet<>();
        private long total;
        private long duplicates;

        Writer(MongoCollection<Document> collection, int batchSize) {
            this.collection = collection;
            this.batchSize = batchSize;
        }

        void add(Document document) {
            if (!batchIds.add(document.get("_id"))) {
                duplicate(document);
                return;
            }
            batch.add(document);
            if (batch.size() >= batchSize) {
                flush();
            }
        }

        void flush() {
            if (batch.isEmpty()) {
                return;
            }
            int failed = 0;
            try {
                collection.insertMany(batch, new InsertManyOptions().ordered(false));
            } catch (MongoBulkWriteException e) {
                for (var error : e.getWriteErrors()) {
                    if (error.getCode() != DUPLICATE_KEY) {
                        throw e;
                    }
                    duplicate(batch.get(error.getIndex()));
                    failed++;
                }
            }
            total += batch.size() - failed;
            batch.clear();
            batchIds.clear();
        }

        private void duplicate(Document document) {
            duplicates++;
            if (duplicates <= MAX_LOGGED_DUPLICATES) {
                LOG.warn("CEP {} repetido, descartado: {}", document.get("_id"), document.get("origem"));
            }
        }
    }
}
