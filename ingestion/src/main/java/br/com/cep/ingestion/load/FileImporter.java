package br.com.cep.ingestion.load;

import br.com.cep.ingestion.layout.Table;
import br.com.cep.ingestion.parser.ParsedRecord;
import br.com.cep.ingestion.parser.RecordParser;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.BulkWriteOptions;
import com.mongodb.client.model.DeleteOneModel;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.InsertOneModel;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
import com.mongodb.client.model.WriteModel;

import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Grava as linhas de um arquivo .TXT em uma collection, em lotes. */
final class FileImporter {

    private static final Logger LOG = LoggerFactory.getLogger(FileImporter.class);
    private static final int MAX_LOGGED_REJECTIONS = 20;
    private static final ReplaceOptions UPSERT = new ReplaceOptions().upsert(true);

    private final int batchSize;

    FileImporter(int batchSize) {
        this.batchSize = batchSize;
    }

    /** Carga do arquivo base: só inserções, sem ordem (mais rápido). */
    FileStats insertAll(MongoCollection<Document> collection, Table table, String file, BufferedReader reader)
            throws IOException {
        return run(collection, RecordParser.forBase(table), file, reader, new BulkWriteOptions().ordered(false),
                parsed -> new InsertOneModel<>(parsed.document()));
    }

    /**
     * Aplicação do delta: INS/UPD viram upsert (atualiza ou insere) e DEL remove pela chave.
     * A gravação é ordenada para respeitar a sequência das linhas do arquivo.
     */
    FileStats applyDelta(MongoCollection<Document> collection, Table table, String file, BufferedReader reader)
            throws IOException {
        return run(collection, RecordParser.forDelta(table), file, reader, new BulkWriteOptions().ordered(true),
                parsed -> switch (parsed.operation()) {
                    case INS, UPD -> new ReplaceOneModel<>(Filters.eq("_id", parsed.id()), parsed.document(), UPSERT);
                    case DEL -> new DeleteOneModel<>(Filters.eq("_id", parsed.id()));
                });
    }

    private FileStats run(MongoCollection<Document> collection, RecordParser parser, String file,
                          BufferedReader reader, BulkWriteOptions options,
                          Function<ParsedRecord, WriteModel<Document>> toWrite) throws IOException {
        var stats = new FileStats(file, collection.getNamespace().getCollectionName());
        List<WriteModel<Document>> batch = new ArrayList<>(batchSize);
        String line;
        long lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            lineNumber++;
            if (line.isBlank()) {
                continue;
            }
            stats.line();
            try {
                batch.add(toWrite.apply(parser.parse(line)));
            } catch (IllegalArgumentException e) {
                stats.rejected();
                if (stats.rejectedCount() <= MAX_LOGGED_REJECTIONS) {
                    LOG.warn("{} linha {} rejeitada ({}): {}", file, lineNumber, e.getMessage(), line);
                }
                continue;
            }
            if (batch.size() >= batchSize) {
                stats.add(collection.bulkWrite(batch, options));
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            stats.add(collection.bulkWrite(batch, options));
        }
        return stats;
    }
}
