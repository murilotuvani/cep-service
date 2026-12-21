package br.com.cep.ingestion.source;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Lê os arquivos .TXT do diretório "Delimitado" de um .zip do eDNE, sem extraí-lo. */
public final class DneArchive implements AutoCloseable {

    /** Codificação dos arquivos texto dos Correios. */
    public static final Charset DATA_CHARSET = StandardCharsets.ISO_8859_1;

    private static final String DIRECTORY = "Delimitado/";

    private final ZipFile zip;

    public DneArchive(Path path) throws IOException {
        // Os nomes de entrada do zip não estão em UTF-8 (ex.: "A_COMUNICADO 4 - Informação...").
        this.zip = new ZipFile(path.toFile(), StandardCharsets.ISO_8859_1);
    }

    /** Arquivo de dados dentro de "Delimitado/". */
    public record Entry(String fileName, ZipEntry zipEntry) {
    }

    public List<Entry> dataFiles() {
        return zip.stream()
                .filter(e -> !e.isDirectory())
                .filter(e -> e.getName().regionMatches(true, 0, DIRECTORY, 0, DIRECTORY.length()))
                .map(e -> new Entry(e.getName().substring(DIRECTORY.length()), e))
                .filter(e -> !e.fileName().contains("/"))
                .filter(e -> !e.fileName().startsWith("~$"))
                .filter(e -> e.fileName().toUpperCase().endsWith(".TXT"))
                .sorted(Comparator.comparing(Entry::fileName))
                .toList();
    }

    public BufferedReader open(Entry entry) throws IOException {
        return new BufferedReader(new InputStreamReader(zip.getInputStream(entry.zipEntry()), DATA_CHARSET),
                1 << 16);
    }

    @Override
    public void close() throws IOException {
        zip.close();
    }
}
