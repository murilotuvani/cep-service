# cep-service

Serviço Spring Boot 4.2.1 (Java 21) que consulta a collection `cep` do MongoDB,
montada pelo projeto [`ingestion`](../ingestion/README.md).

Ele responde a uma única rota:

```
GET /{cep}
```

`{cep}` são os 8 dígitos do CEP, sem hífen.

| Situação | Resposta |
|---|---|
| CEP encontrado | `200`, `application/json`, com o documento da collection `cep` (veja abaixo) |
| CEP não encontrado | `404`, sem corpo |
| Caminho que não tem 8 dígitos (`/123`, `/01001-000`) | `404` |
| Método diferente de GET | `405` |

## Build

```powershell
mvn clean package
```

O resultado é `target/cep-service.jar`.

## Execução

O serviço atende na porta **8383**.

```powershell
$env:MONGODB_URI = "mongodb://usuario:senha@localhost:27017/?authSource=admin"; java -jar target/cep-service.jar
```

| Variável | Padrão | Uso |
|---|---|---|
| `MONGODB_URI` | `mongodb://localhost:27017` | Conexão com o MongoDB |
| `MONGODB_DATABASE` | `cep` | Banco onde está a collection `cep` |

## Log

Cada requisição gera uma linha em INFO com o CEP pesquisado, o status, o tempo total em
milissegundos (da chegada da requisição até a resposta pronta) e o corpo da resposta:

```
GET /29230000 cep=29230000 status=200 tempo=2 ms resposta={"cep":"29230000","tipo":"LOCALIDADE",...}
GET /00000000 cep=00000000 status=404 tempo=1 ms resposta=
```

## Exemplos

### LOGRADOURO

- http://localhost:8383/01001000 — Praça da Sé, São Paulo/SP
- http://localhost:8383/20040020 — Praça Pio X, Rio de Janeiro/RJ

### LOCALIDADE

- http://localhost:8383/29230000 — Anchieta/ES, município com CEP único (`locSituacao` `0`)
- http://localhost:8383/01000001 — São Paulo/SP, CEP inicial da faixa do município (`locSituacao` `1`)

### GRANDE_USUARIO

- http://localhost:8383/84010959 — AGF Machado Clique e Retire, Ponta Grossa/PR
- http://localhost:8383/55398959 — AC Jucati Clique e Retire, Jucati/PE

### UNIDADE_OPERACIONAL

- http://localhost:8383/74675970 — AGF Guanabara, Goiânia/GO
- http://localhost:8383/29360970 — AC Castelo, Castelo/ES

### CAIXA_POSTAL_COMUNITARIA

- http://localhost:8383/94380990 — Mato Grande, Glorinha/RS
- http://localhost:8383/83210992 — Jardim Santa Helena, Paranaguá/PR

### CEP inexistente (404)

- http://localhost:8383/00000000

Exemplo de resposta:

```json
{
  "cep": "29230000",
  "tipo": "LOCALIDADE",
  "uf": "ES",
  "locNu": 1810,
  "locNome": "Anchieta",
  "locNomeAbrev": "Anchieta",
  "locTipo": "M",
  "locSituacao": "0"
}
```

A resposta é o documento da collection `cep` com duas diferenças:

- o `_id` sai como `cep`, no início do documento;
- os campos `origemNome` e `origemId` não são devolvidos.


Ficando apenas com a collection cep.
```json
db.getCollectionNames().forEach((name) => {
  if (name !== "cep") {
    db.getCollection(name).drop();
    print("Removida: " + name);
  }
});
```

curl -i http://127.0.0.1:8383/01001000