package br.com.cep.ingestion.parser;

/** Operação de um registro. Registros do arquivo base são sempre {@link #INS}. */
public enum Operation {
    INS,
    UPD,
    DEL
}
