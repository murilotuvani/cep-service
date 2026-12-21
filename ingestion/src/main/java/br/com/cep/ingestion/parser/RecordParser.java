package br.com.cep.ingestion.parser;

import br.com.cep.ingestion.layout.Field;
import br.com.cep.ingestion.layout.FieldType;
import br.com.cep.ingestion.layout.Table;

import java.util.List;
import java.util.Map;

import org.bson.Document;

/**
 * Converte uma linha delimitada por "@" em documento do MongoDB, segundo o leiaute da tabela.
 *
 * <p>Campos vazios (opcionais) não são gravados. Colunas que faltam no fim da linha são tratadas
 * como vazias; colunas a mais só são aceitas se estiverem vazias.
 */
public final class RecordParser {

    public static final String SEPARATOR = "@";

    private final Table table;
    private final List<String> columns;
    private final Map<String, Field> fields;

    private RecordParser(Table table, List<String> columns) {
        this.table = table;
        this.columns = columns;
        this.fields = table.fieldsByName();
    }

    public static RecordParser forBase(Table table) {
        return new RecordParser(table, table.baseColumns());
    }

    public static RecordParser forDelta(Table table) {
        if (!table.hasDelta()) {
            throw new IllegalArgumentException(table.collection() + " não tem arquivo delta");
        }
        return new RecordParser(table, table.deltaColumns());
    }

    public ParsedRecord parse(String line) {
        String[] values = line.split(SEPARATOR, -1);
        for (int i = columns.size(); i < values.length; i++) {
            if (!values[i].isBlank()) {
                throw new IllegalArgumentException("esperados " + columns.size() + " campos, encontrados "
                        + values.length);
            }
        }

        var document = new Document();
        Operation operation = Operation.INS;
        for (int i = 0; i < columns.size(); i++) {
            String column = columns.get(i);
            String value = i < values.length ? values[i].strip() : "";
            if (column.equals(Table.OPERATION)) {
                operation = parseOperation(value);
            } else if (!column.startsWith("#") && !value.isEmpty()) {
                document.append(column, convert(fields.get(column), value));
            }
        }
        Object id = buildId(document);
        var withId = new Document("_id", id);
        withId.putAll(document);
        return new ParsedRecord(operation, id, withId);
    }

    private Object buildId(Document document) {
        List<String> keys = table.keys();
        for (String key : keys) {
            if (!document.containsKey(key)) {
                throw new IllegalArgumentException("campo chave vazio: " + key);
            }
        }
        if (keys.size() == 1) {
            return document.get(keys.getFirst());
        }
        var id = new Document();
        keys.forEach(key -> id.append(key, document.get(key)));
        return id;
    }

    private static Operation parseOperation(String value) {
        try {
            return Operation.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("operação inválida: '" + value + "'");
        }
    }

    private static Object convert(Field field, String value) {
        if (field.type() == FieldType.NUMBER) {
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("campo " + field.name() + " não numérico: '" + value + "'");
            }
        }
        return value;
    }
}
