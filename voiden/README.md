# Requisições Versionadas no Voiden — MADR

Coleção de requisições da API **MADR** no formato nativo `.void` ([voiden.md](https://voiden.md)), versionada no Git junto com o código.

## Configuração de Ambiente (Fora do Git)

1. Copie o template de exemplo para criar seu arquivo local `.env` (ignorado pelo `.gitignore`):
   ```bash
   cp voiden/.env.example voiden/.env
   ```
2. Preencha `BASE_URL`, `MADR_USERNAME`, `MADR_EMAIL` e `MADR_SENHA` no `voiden/.env`.
3. Abra a pasta `voiden/` como workspace no aplicativo **Voiden** (também é possível importar/validar o schema OpenAPI gerado pelo `springdoc` em `{{BASE_URL}}/v3/api-docs`).

## Ordem Recomendada de Execução (Encadeamento Automático)

1. **`conta/criar-conta.void`** (`POST /conta`) -> cadastra a conta e grava `CONTA_ID` em runtime.
2. **`token/obter-token.void`** (`POST /token`) -> autentica e grava `ACCESS_TOKEN` em runtime, alimentando todas as rotas protegidas.
3. **`token/renovar-token.void`** (`POST /refresh-token`) -> renova o JWT e atualiza `ACCESS_TOKEN`.
4. **`romancista/*.void`** -> cria (`ROMANCISTA_ID`), lista, busca, atualiza e testa `401` / `404` / `409`.
5. **`livro/*.void`** -> cria (`LIVRO_ID`), lista paginado, busca, atualiza, exclui e testa `400` / `401` / `404` / `409`.
6. **`conta/atualizar-conta.void`** e **`conta/excluir-conta.void`** -> testa autorização de dono (`200` / `204`) e bloqueio `403 Forbidden` em conta de terceiros.
