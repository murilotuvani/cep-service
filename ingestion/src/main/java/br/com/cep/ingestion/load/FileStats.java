package br.com.cep.ingestion.load;

import com.mongodb.bulk.BulkWriteResult;

import org.bson.Document;

/** Contadores do processamento de um arquivo .TXT. */
public final class FileStats {

    private final String file;
    private final String collection;
    private long lines;
    private long inserted;
    private long upserted;
    private long modified;
    private long deleted;
    private long rejected;

    public FileStats(String file, String collection) {
        this.file = file;
        this.collection = collection;
    }

    void line() {
        lines++;
    }

    void rejected() {
        rejected++;
    }

    void add(BulkWriteResult result) {
        inserted += result.getInsertedCount();
        upserted += result.getUpserts().size();
        modified += result.getModifiedCount();
        deleted += result.getDeletedCount();
    }

    public long rejectedCount() {
        return rejected;
    }

    public Document toDocument() {
        return new Document("arquivo", file)
                .append("collection", collection)
                .append("linhas", lines)
                .append("inseridos", inserted)
                .append("upserts", upserted)
                .append("alterados", modified)
                .append("excluidos", deleted)
                .append("rejeitados", rejected);
    }

    @Override
    public String toString() {
        return "%s -> %s: linhas=%d inseridos=%d upserts=%d alterados=%d excluidos=%d rejeitados=%d"
                .formatted(file, collection, lines, inserted, upserted, modified, deleted, rejected);
    }
}
