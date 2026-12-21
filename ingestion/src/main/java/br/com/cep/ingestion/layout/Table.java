package br.com.cep.ingestion.layout;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Leiaute de uma tabela do eDNE Básico (diretório "Delimitado").
 *
 * @param collection   nome da collection no MongoDB
 * @param baseFile     padrão do nome do(s) arquivo(s) no eDNE_Basico (ex.: LOG_LOGRADOURO_XX.TXT)
 * @param deltaFile    nome do arquivo no eDNE_Delta_Basico, ou {@code null} se a tabela não tem delta
 * @param fields       campos do arquivo base, na ordem do leiaute
 * @param keys         campos que formam a chave primária (viram o _id do documento)
 * @param deltaColumns colunas do arquivo delta, na ordem do leiaute; {@link #OPERATION} marca a
 *                     coluna de operação (INS/UPD/DEL) e nomes iniciados por "#" são ignorados
 * @param indexes      índices secundários criados após a carga base
 */
public record Table(
        String collection,
        Pattern baseFile,
        String deltaFile,
        List<Field> fields,
        List<String> keys,
        List<String> deltaColumns,
        List<List<String>> indexes) {

    /** Coluna de operação do arquivo delta. */
    public static final String OPERATION = "#operacao";
    /** Coluna "CEP anterior" do delta: informativa, não é gravada. */
    public static final String PREVIOUS_CEP = "#cep_ant";

    public Table {
        fields = List.copyOf(fields);
        keys = List.copyOf(keys);
        deltaColumns = deltaColumns == null ? null : List.copyOf(deltaColumns);
        indexes = List.copyOf(indexes);
        var names = fields.stream().map(Field::name).collect(Collectors.toSet());
        if (!names.containsAll(keys)) {
            throw new IllegalArgumentException(collection + ": chave fora dos campos " + keys);
        }
        if (deltaColumns != null && !deltaColumns.contains(OPERATION)) {
            throw new IllegalArgumentException(collection + ": delta sem coluna de operação");
        }
    }

    public boolean hasDelta() {
        return deltaFile != null;
    }

    public boolean matchesBaseFile(String fileName) {
        return baseFile.matcher(fileName).matches();
    }

    public Map<String, Field> fieldsByName() {
        return fields.stream().collect(Collectors.toMap(Field::name, Function.identity()));
    }

    /** Colunas do arquivo base: os próprios campos, na ordem do leiaute. */
    public List<String> baseColumns() {
        return fields.stream().map(Field::name).toList();
    }
}
