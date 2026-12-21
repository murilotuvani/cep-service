# cep-service

Consulta de CEP a partir da base eDNE dos Correios, gravada no MongoDB.

| Pasta | Conteúdo |
|---|---|
| [`data`](data/README.md) | Zips do eDNE Básico e dos Deltas (não versionados) |
| [`ingestion`](ingestion/README.md) | Importa os zips para o banco `cep` e monta a collection `cep` |
| [`service`](service/README.md) | Serviço Spring Boot que responde `GET /{cep}` na porta 8383 |

## Backup e restauração do banco `cep`

O backup é feito com `mongodump` em um único arquivo compactado (`--archive` + `--gzip`).
Ele inclui todas as collections do banco: as tabelas `log_*` e `ect_pais`, a `cep`
(com seus índices) e a `_ingestao`, que guarda quais zips já foram importados.
O arquivo tem cerca de 105 MB.

Os comandos abaixo usam o MongoDB no container Docker `mongodb`. Troque `usuario` e
`senha` pelas credenciais do seu ambiente.

### mongodump

Gera o arquivo dentro do container e copia para a máquina:

```powershell
docker exec mongodb mongodump -u usuario -p senha --authenticationDatabase admin --db cep --gzip --archive=/tmp/cep.archive.gz
```

```powershell
docker cp mongodb:/tmp/cep.archive.gz .\cep.archive.gz
```

```powershell
docker exec mongodb rm /tmp/cep.archive.gz
```

### mongorestore

Copia o arquivo para o container e restaura. `--drop` apaga cada collection antes de
restaurá-la, substituindo o conteúdo atual do banco `cep`:

```powershell
docker cp .\cep.archive.gz mongodb:/tmp/cep.archive.gz
```

```powershell
docker exec mongodb mongorestore -u usuario -p senha --authenticationDatabase admin --gzip --archive=/tmp/cep.archive.gz --nsInclude="cep.*" --drop
```

```powershell
docker exec mongodb rm /tmp/cep.archive.gz
```

Para restaurar em outro banco, por exemplo `cep_copia`, troque `--nsInclude` por
`--nsFrom="cep.*" --nsTo="cep_copia.*"`.

### Sem Docker

Com as [MongoDB Database Tools](https://www.mongodb.com/docs/database-tools/) instaladas
na máquina, os mesmos comandos funcionam direto, informando a conexão por `--uri`:

```powershell
mongodump --uri="mongodb://usuario:senha@localhost:27017/?authSource=admin" --db cep --gzip --archive=cep.archive.gz
```

```powershell
mongorestore --uri="mongodb://usuario:senha@localhost:27017/?authSource=admin" --gzip --archive=cep.archive.gz --nsInclude="cep.*" --drop
```

> Não redirecione a saída do `mongodump` com `>` no PowerShell 5.1 (por exemplo,
> `--archive > cep.archive.gz`): ele regrava o fluxo binário como texto e o arquivo fica
> corrompido. Use sempre `--archive=<arquivo>`.

O arquivo `*.archive.gz` está no `.gitignore` e não é versionado.
