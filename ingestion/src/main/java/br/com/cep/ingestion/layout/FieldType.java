package br.com.cep.ingestion.layout;

/**
 * NUMBER: campos NUMBER(n) do leiaute, gravados como inteiro.
 * TEXT: campos CHAR/VARCHAR, gravados como texto (CEPs mantêm zeros à esquerda).
 */
public enum FieldType {
    NUMBER,
    TEXT
}
