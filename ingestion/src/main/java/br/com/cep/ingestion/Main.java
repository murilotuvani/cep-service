package br.com.cep.ingestion;

import br.com.cep.ingestion.load.Ingestion;
import br.com.cep.ingestion.source.DneFile;

import com.mongodb.client.MongoClients;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Uso: {@code java -jar cep-ingestion.jar [--data-dir=DIR] [--uri=URI] [--database=NOME] [--batch-size=N] [--full] [--rebuild-cep]}
 *
 * <p>Sem argumentos, lê {@code ../data} e usa as variáveis de ambiente {@code MONGODB_URI}
 * (padrão {@code mongodb://localhost:27017}) e {@code MONGODB_DATABASE} (padrão {@code cep}).
 */
public final class Main {

    private static final Logger LOG = LoggerFactory.getLogger(Main.class);

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        Path dataDir = Path.of("../data");
        String uri = env("MONGODB_URI", "mongodb://localhost:27017");
        String database = env("MONGODB_DATABASE", "cep");
        int batchSize = 5_000;
        boolean full = false;
        boolean rebuildCep = false;

        for (String arg : args) {
            String value = arg.contains("=") ? arg.substring(arg.indexOf('=') + 1) : "";
            switch (arg.contains("=") ? arg.substring(0, arg.indexOf('=')) : arg) {
                case "--data-dir" -> dataDir = Path.of(value);
                case "--uri" -> uri = value;
                case "--database" -> database = value;
                case "--batch-size" -> batchSize = Integer.parseInt(value);
                case "--full" -> full = true;
                case "--rebuild-cep" -> rebuildCep = true;
                case "--help", "-h" -> {
                    usage();
                    return;
                }
                default -> {
                    System.err.println("Argumento desconhecido: " + arg);
                    usage();
                    System.exit(2);
                }
            }
        }

        if (!Files.isDirectory(dataDir)) {
            System.err.println("Diretório de dados não encontrado: " + dataDir.toAbsolutePath());
            System.exit(2);
        }

        var start = Instant.now();
        var files = DneFile.scan(dataDir);
        LOG.info("{} arquivo(s) eDNE em {}", files.size(), dataDir.toAbsolutePath().normalize());
        try (var client = MongoClients.create(uri)) {
            new Ingestion(client.getDatabase(database), batchSize).run(files, full, rebuildCep);
        }
        LOG.info("Concluído em {}s", Duration.between(start, Instant.now()).toSeconds());
    }

    private static String env(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static void usage() {
        System.out.println("""
                Uso: java -jar cep-ingestion.jar [opções]
                  --data-dir=DIR     diretório com os .zip do eDNE (padrão: ../data)
                  --uri=URI          connection string do MongoDB (padrão: $MONGODB_URI ou mongodb://localhost:27017)
                  --database=NOME    banco de dados (padrão: $MONGODB_DATABASE ou cep)
                  --batch-size=N     registros por bulkWrite (padrão: 5000)
                  --full             recarrega o eDNE_Basico e reaplica todos os deltas
                  --rebuild-cep      recria a collection cep mesmo sem novos arquivos
                """);
    }
}
