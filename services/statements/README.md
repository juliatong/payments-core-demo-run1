# statements

Serves account statement summaries to mobile and internet banking.
Reads the nightly summary file written by the legacy batch program `STMTGEN`.

| | |
|---|---|
| Owner | payments-core |
| On call | #payments-core-oncall |
| Runtime | Java 21, no framework (`com.sun.net.httpserver`) |
| Build | `docker build services/statements` (runs the unit tests) |
| CI | `.github/workflows/statements.yml` |
| Config | `STMT_SUMMARY_FILE` (required), `PORT` (default 8080) |
| Live in | every cell, see `deploy/cells.yaml` |

## API
- `GET /statements/{account}`: the account's summary as JSON, or 404.
- `GET /health`: `ok`.

Every response carries `X-Served-By: statements`.
