package br.com.cep.ingestion.source;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Arquivo .zip do eDNE: eDNE_Basico_aammr.zip ou eDNE_Delta_Basico_aammr.zip
 * (aa = ano, mm = mês, r = release).
 */
public record DneFile(Path path, Kind kind, String version) {

    public enum Kind { BASE, DELTA }

    private static final Pattern NAME = Pattern.compile("eDNE_(Delta_)?Basico_(\\d{5})\\.zip",
            Pattern.CASE_INSENSITIVE);

    public String name() {
        return path.getFileName().toString();
    }

    public static Optional<DneFile> of(Path path) {
        var matcher = NAME.matcher(path.getFileName().toString());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        var kind = matcher.group(1) == null ? Kind.BASE : Kind.DELTA;
        return Optional.of(new DneFile(path, kind, matcher.group(2)));
    }

    /** Arquivos eDNE do diretório, em ordem alfabética do nome. */
    public static List<DneFile> scan(Path directory) throws IOException {
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(Files::isRegularFile)
                    .map(DneFile::of)
                    .flatMap(Optional::stream)
                    .sorted(Comparator.comparing(DneFile::name))
                    .toList();
        }
    }
}
