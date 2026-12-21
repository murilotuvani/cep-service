package br.com.cep.service;

import org.bson.Document;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Única rota do serviço: {@code GET /99999999}. */
@RestController
public class CepController {

    private final CepRepository repository;

    public CepController(CepRepository repository) {
        this.repository = repository;
    }

    @GetMapping(path = "/{cep:\\d{8}}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Document> find(@PathVariable String cep) {
        return repository.findByCep(cep)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
