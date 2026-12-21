package br.com.cep.ingestion.load;

import br.com.cep.ingestion.cep.CepCollectionBuilder;
import br.com.cep.ingestion.layout.Layouts;
import br.com.cep.ingestion.layout.Table;
import br.com.cep.ingestion.source.DneArchive;
import br.com.cep.ingestion.source.DneFile;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Processa os .zip do eDNE: primeiro o eDNE_Basico (recria uma collection por tabela) e depois,
 * em ordem alfabética, os eDNE_Delta_Basico (inserem, atualizam e excluem registros nas mesmas
 * collections).
 */
public final class Ingestion {

    private static final Logger LOG = LoggerFactory.getLogger(Ingestion.class);

    private final MongoDatabase database;
    private final IngestionControl control;
    private final FileImporter importer;
    private final CepCollectionBuilder cepBuilder;

    public Ingestion(MongoDatabase database, int batchSize) {
        this.database = database;
        this.control = new IngestionControl(database);
        this.importer = new FileImporter(batchSize);
        this.cepBuilder = new CepCollectionBuilder(database, batchSize);
    }

    /**
     * @param files     arquivos encontrados no diretório de dados, em ordem alfabética
     * @param forceBase recarrega o arquivo base mesmo que ele já tenha sido importado
     * @param forceCep  recria a collection {@code cep} mesmo que nada tenha sido importado
     */
    public void run(List<DneFile> files, boolean forceBase, boolean forceCep) throws IOException {
        var bases = files.stream().filter(f -> f.kind() == DneFile.Kind.BASE).toList();
        var deltas = files.stream().filter(f -> f.kind() == DneFile.Kind.DELTA).toList();
        var latestBase = bases.isEmpty() ? null : bases.getLast();
        if (bases.size() > 1) {
            LOG.warn("Há {} arquivos eDNE_Basico; será usado o mais recente: {}", bases.size(), latestBase.name());
        }

        var loaded = control.loadedBase();
        String baseVersion;
        boolean changed = false;
        boolean newerBase = latestBase != null && loaded.isPresent()
                && latestBase.version().compareTo(loaded.get().getString("versao")) > 0;
        if (forceBase || loaded.isEmpty() || newerBase) {
            if (latestBase == null) {
                throw new IllegalStateException("Nenhum arquivo eDNE_Basico_aammr.zip encontrado");
            }
            loadBase(latestBase);
            changed = true;
            baseVersion = latestBase.version();
        } else {
            baseVersion = loaded.get().getString("versao");
            LOG.info("Base {} já importada; aplicando apenas deltas pendentes", loaded.get().getString("_id"));
        }

        for (DneFile delta : deltas) {
            if (delta.version().compareTo(baseVersion) < 0) {
                LOG.info("Ignorando {}: anterior à base {}", delta.name(), baseVersion);
            } else if (control.isDone(delta)) {
                LOG.debug("{} já aplicado", delta.name());
            } else {
                applyDelta(delta);
                changed = true;
            }
        }

        boolean cepMissing = !database.listCollectionNames().into(new ArrayList<>())
                .contains(CepCollectionBuilder.COLLECTION);
        if (changed || cepMissing || forceCep) {
            cepBuilder.rebuild();
        } else {
            LOG.info("Nada novo importado; collection {} mantida", CepCollectionBuilder.COLLECTION);
        }
    }

    private void loadBase(DneFile file) throws IOException {
        LOG.info("Importando base {}", file.name());
        control.reset();
        control.started(file);
        var stats = new ArrayList<FileStats>();
        try (var archive = new DneArchive(file.path())) {
            for (var group : groupByTable(archive.dataFiles(), true).entrySet()) {
                Table table = group.getKey();
                var collection = database.getCollection(table.collection());
                collection.drop();
                database.createCollection(table.collection());
                for (var entry : group.getValue()) {
                    try (var reader = archive.open(entry)) {
                        var fileStats = importer.insertAll(collection, table, entry.fileName(), reader);
                        LOG.info("  {}", fileStats);
                        stats.add(fileStats);
                    }
                }
                createIndexes(table);
            }
        }
        control.finished(file, stats);
        LOG.info("Base {} importada", file.name());
    }

    private void applyDelta(DneFile file) throws IOException {
        LOG.info("Aplicando delta {}", file.name());
        control.started(file);
        var stats = new ArrayList<FileStats>();
        try (var archive = new DneArchive(file.path())) {
            for (var group : groupByTable(archive.dataFiles(), false).entrySet()) {
                Table table = group.getKey();
                var collection = database.getCollection(table.collection());
                for (var entry : group.getValue()) {
                    try (var reader = archive.open(entry)) {
                        var fileStats = importer.applyDelta(collection, table, entry.fileName(), reader);
                        LOG.info("  {}", fileStats);
                        stats.add(fileStats);
                    }
                }
            }
        }
        control.finished(file, stats);
    }

    /** Agrupa os arquivos do zip por tabela, na ordem de {@link Layouts#TABLES}. */
    private static Map<Table, List<DneArchive.Entry>> groupByTable(List<DneArchive.Entry> entries, boolean base) {
        var byTable = new LinkedHashMap<Table, List<DneArchive.Entry>>();
        Layouts.TABLES.forEach(t -> byTable.put(t, new ArrayList<>()));
        for (var entry : entries) {
            var table = base ? Layouts.forBaseFile(entry.fileName()) : Layouts.forDeltaFile(entry.fileName());
            table.ifPresentOrElse(t -> byTable.get(t).add(entry),
                    () -> LOG.warn("Arquivo sem leiaute conhecido, ignorado: {}", entry.fileName()));
        }
        byTable.values().removeIf(List::isEmpty);
        return byTable;
    }

    private void createIndexes(Table table) {
        var collection = database.getCollection(table.collection());
        for (List<String> fields : table.indexes()) {
            var name = String.join("_", fields);
            collection.createIndex(Indexes.ascending(fields), new IndexOptions().name(name));
        }
    }
}
