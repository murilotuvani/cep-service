package br.com.cep.ingestion.layout;

/**
 * Campo de um arquivo do eDNE. O nome é o do leiaute dos Correios em minúsculas
 * e é usado como nome do campo no documento do MongoDB.
 */
public record Field(String name, FieldType type) {

    public static Field number(String name) {
        return new Field(name, FieldType.NUMBER);
    }

    public static Field text(String name) {
        return new Field(name, FieldType.TEXT);
    }
}
