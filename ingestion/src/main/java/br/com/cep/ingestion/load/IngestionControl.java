package br.com.cep.ingestion.load;

import br.com.cep.ingestion.source.DneFile;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.Sorts;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import org.bson.Document;

/**
 * Registra, na collection {@value #COLLECTION}, quais .zip já foram importados. Assim uma nova
 * execução aplica apenas os deltas que ainda não foram processados.
 */
public final class IngestionControl {

    public static final String COLLECTION = "_ingestao";

    private static final String DONE = "CONCLUIDO";
    private static final String RUNNING = "EM_ANDAMENTO";

    private final MongoCollection<Document> collection;

    public IngestionControl(MongoDatabase database) {
        this.collection = database.getCollection(COLLECTION);
    }

    /** Arquivo base concluído (nome e versão), se houver. */
    public Optional<Document> loadedBase() {
        return Optional.ofNullable(collection
                .find(Filters.and(Filters.eq("tipo", DneFile.Kind.BASE.name()), Filters.eq("status", DONE)))
                .sort(Sorts.descending("versao"))
                .first());
    }

    public boolean isDone(DneFile file) {
        return collection.find(Filters.and(Filters.eq("_id", file.name()), Filters.eq("status", DONE)))
                .first() != null;
    }

    /** Esquece todo o histórico (usado antes de recarregar o arquivo base). */
    public void reset() {
        collection.deleteMany(new Document());
    }

    public void started(DneFile file) {
        save(file, RUNNING, List.of());
    }

    public void finished(DneFile file, List<FileStats> stats) {
        save(file, DONE, stats.stream().map(FileStats::toDocument).toList());
    }

    private void save(DneFile file, String status, List<Document> files) {
        var now = Date.from(Instant.now());
        var document = new Document("_id", file.name())
                .append("tipo", file.kind().name())
                .append("versao", file.version())
                .append("status", status)
                .append("atualizadoEm", now)
                .append("arquivos", files);
        collection.replaceOne(Filters.eq("_id", file.name()), document, new ReplaceOptions().upsert(true));
    }
}
