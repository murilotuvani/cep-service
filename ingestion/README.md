# cep-ingestion

Importa a base **eDNE Básico** dos Correios (arquivos do diretório `Delimitado`, separador `@`,
codificação ISO-8859-1) para o MongoDB, usando o driver nativo (`mongodb-driver-sync`).

## Como funciona

1. Procura em `../data` os arquivos `eDNE_Basico_aammr.zip` e `eDNE_Delta_Basico_aammr.zip`
   (lidos direto do zip, sem extrair).
2. **Base** (`eDNE_Basico_aammr.zip`): cada arquivo `.TXT` vira uma collection, apagada e criada
   de novo. Os 27 arquivos `LOG_LOGRADOURO_XX.TXT` (um por UF) vão todos para a collection
   `log_logradouro`, porque o delta traz os logradouros num arquivo só. Os índices são criados no fim.
3. **Deltas** (`eDNE_Delta_Basico_aammr.zip`), em ordem alfabética: `INS` e `UPD` fazem upsert
   (atualizam o registro ou o inserem), e `DEL` exclui pela chave. As linhas de cada arquivo são
   gravadas na ordem em que aparecem.
4. A collection `_ingestao` registra cada zip importado. Numa nova execução, só são aplicados
   os deltas que ainda não foram processados. Se aparecer um `eDNE_Basico` mais recente, a base é
   recarregada e os deltas anteriores a ela são ignorados.
5. No fim, se algo foi importado (ou se a collection não existe), a collection `cep` é recriada
   a partir das demais (veja abaixo).

Se a execução for interrompida, basta rodar de novo. Uma base pela metade é recarregada do
zero, e um delta pela metade é reaplicado desde o início. Reaplicar um delta dá o mesmo resultado.

## Collections

| Collection             | Arquivo base                 | Arquivo delta                  | `_id`                                     |
|------------------------|------------------------------|--------------------------------|-------------------------------------------|
| `ect_pais`             | `ECT_PAIS.TXT`               | –                              | `pai_sg`                                  |
| `log_faixa_uf`         | `LOG_FAIXA_UF.TXT`           | `DELTA_LOG_FAIXA_UF.TXT`       | `{ufe_sg, ufe_cep_ini}`                   |
| `log_localidade`       | `LOG_LOCALIDADE.TXT`         | `DELTA_LOG_LOCALIDADE.TXT`     | `loc_nu`                                  |
| `log_var_loc`          | `LOG_VAR_LOC.TXT`            | –                              | `{loc_nu, val_nu}`                        |
| `log_faixa_localidade` | `LOG_FAIXA_LOCALIDADE.TXT`   | `DELTA_LOG_FAIXA_LOC.TXT`      | `{loc_nu, loc_cep_ini, loc_tipo_faixa}`   |
| `log_bairro`           | `LOG_BAIRRO.TXT`             | `DELTA_LOG_BAIRRO.TXT`         | `bai_nu`                                  |
| `log_var_bai`          | `LOG_VAR_BAI.TXT`            | –                              | `{bai_nu, vdb_nu}`                        |
| `log_faixa_bairro`     | `LOG_FAIXA_BAIRRO.TXT`       | `DELTA_LOG_FAIXA_BAI.TXT`      | `{bai_nu, fcb_cep_ini}`                   |
| `log_cpc`              | `LOG_CPC.TXT`                | `DELTA_LOG_CPC.TXT`            | `cpc_nu`                                  |
| `log_faixa_cpc`        | `LOG_FAIXA_CPC.TXT`          | `DELTA_LOG_FAIXA_CPC.TXT`      | `{cpc_nu, cpc_inicial}`                   |
| `log_logradouro`       | `LOG_LOGRADOURO_XX.TXT`      | `DELTA_LOG_LOGRADOURO.TXT`     | `log_nu`                                  |
| `log_var_log`          | `LOG_VAR_LOG.TXT`            | –                              | `{log_nu, vlo_nu}`                        |
| `log_num_sec`          | `LOG_NUM_SEC.TXT`            | `DELTA_LOG_NUM_SEC.TXT`        | `log_nu`                                  |
| `log_grande_usuario`   | `LOG_GRANDE_USUARIO.TXT`     | `DELTA_LOG_GRANDE_USUARIO.TXT` | `gru_nu`                                  |
| `log_unid_oper`        | `LOG_UNID_OPER.TXT`          | `DELTA_LOG_UNID_OPER.TXT`      | `uop_nu`                                  |
| `log_faixa_uop`        | `LOG_FAIXA_UOP.TXT`          | `DELTA_LOG_FAIXA_UOP.TXT`      | `{uop_nu, fnc_inicial}`                   |

- Os campos têm os nomes do leiaute em minúsculas (`loc_nu`, `ufe_sg`, `cep`...). O `_id` repete a
  chave, e os campos da chave também ficam no documento.
- Campos `NUMBER` são gravados como inteiro. `CHAR`/`VARCHAR` (inclusive o CEP) são gravados como
  texto, mantendo os zeros à esquerda. Campos opcionais vazios não são gravados.
- As colunas de operação e de CEP anterior (`CEP_ANT`) do delta não são gravadas.
- Os leiautes ficam em `src/main/java/br/com/cep/ingestion/layout/Layouts.java`.

## Collection `cep`

Um documento por CEP (`_id`), unindo `log_logradouro`, `log_localidade` (com as faixas de
`log_faixa_localidade`), `log_grande_usuario`, `log_unid_oper` e `log_cpc`. O documento é plano, sem campos
embutidos, e traz os nomes de localidade, bairro e logradouro já resolvidos:

```json
{
  "_id": "15506602",
  "tipo": "LOGRADOURO",
  "uf": "SP",
  "locNu": 9789,
  "locNome": "Votuporanga",
  "locNomeAbrev": "Votuporanga",
  "locTipo": "M",
  "baiNu": 118503,
  "bairroNome": "Conjunto Habitacional Thui Seba",
  "bairroNomeAbrev": "Cj Hab Thui Seba",
  "logNu": 1769046,
  "logTipo": "Rua",
  "logNome": "Divina Jesus de Paula",
  "logNomeAbrev": "R Divina J de Paula",
  "logUsaTipo": true,
  "origemNome": "log_logradouro",
  "origemId": 1769046
}
```

| Campos                                                                  | Presentes em                                              |
|-------------------------------------------------------------------------|-----------------------------------------------------------|
| `_id`, `tipo`, `uf`, `locNu`, `locNome`, `locNomeAbrev`, `locTipo`, `origemNome`, `origemId` | todos                                  |
| `locSituacao`                                                           | `LOCALIDADE`                                              |
| `baiNu`, `bairroNome`, `bairroNomeAbrev`                                | `LOGRADOURO`, `GRANDE_USUARIO`, `UNIDADE_OPERACIONAL`     |
| `logNu`, `logTipo`, `logNome`, `logNomeAbrev`, `logComplemento`, `logUsaTipo` | `LOGRADOURO`; `GRANDE_USUARIO` e `UNIDADE_OPERACIONAL` quando informado |
| `nome`, `nomeAbrev`, `endereco`                                         | `GRANDE_USUARIO`, `UNIDADE_OPERACIONAL`, `CAIXA_POSTAL_COMUNITARIA` (sem `nomeAbrev`) |
| `caixaPostal`                                                           | `UNIDADE_OPERACIONAL`                                     |

- `locTipo`: `M` município, `D` distrito, `P` povoado.
- `locSituacao` (`LOC_IN_SIT`): `0` localidade não codificada por logradouro (um CEP único para a
  localidade), `1` codificada por logradouro, `2` distrito ou povoado inserido na codificação por
  logradouro, `3` em fase de codificação por logradouro.
- CEPs de localidade (`tipo` `LOCALIDADE`): o CEP próprio da localidade, quando existe
  (localidades não codificadas por logradouro), e o CEP inicial (`loc_cep_ini`) de cada faixa em
  `log_faixa_localidade`. Uma localidade com várias faixas gera um documento para cada CEP inicial
  distinto, com os mesmos dados da localidade. As faixas `T` (total do município) e `C` (sede
  urbana) costumam ter o mesmo CEP inicial e geram um documento só.
- Campos opcionais ausentes não são gravados. Se a referência (localidade, bairro, logradouro) não
  existe nos dados, fica só a chave (`locNu`, `baiNu`, `logNu`).
- Se um CEP aparece mais de uma vez, fica um só, na ordem: logradouro, grande usuário,
  unidade operacional, caixa postal comunitária e, por último, localidade. Assim, o CEP inicial de
  uma faixa que também é CEP de um logradouro (ou de outro tipo) fica com esse registro. Entre
  localidades, o CEP próprio prevalece sobre o CEP inicial de faixa (caso de distritos cujo CEP é o
  início da faixa do município). Entre logradouros vence o de maior `log_nu`
  (o mais recente); isso acontece porque alguns deltas trocam a chave de um logradouro com `UPD`
  sem excluir a antiga.
- A collection é montada em `cep_tmp` e renomeada para `cep` no fim, então quem consulta nunca vê
  uma versão pela metade.
- Índices: `_id` (CEP), `uf` + `locNome` e `locNu`.

## Build e execução

Requer Java 25 e Maven.

```powershell
mvn package
```

```powershell
$env:MONGODB_URI = "mongodb://usuario:senha@localhost:27017/?authSource=admin"
```

```powershell
java -jar target/cep-ingestion-1.0.0-SNAPSHOT.jar
```

Opções:

| Opção              | Padrão                                                   |
|--------------------|----------------------------------------------------------|
| `--data-dir=DIR`   | `../data`                                                |
| `--uri=URI`        | `$MONGODB_URI` ou `mongodb://localhost:27017`            |
| `--database=NOME`  | `$MONGODB_DATABASE` ou `cep`                             |
| `--batch-size=N`   | `5000`                                                   |
| `--full`           | recarrega o `eDNE_Basico` e reaplica todos os deltas     |
| `--rebuild-cep`    | recria a collection `cep` mesmo sem arquivos novos       |
