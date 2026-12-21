# transfer-check

The transfer check, migrated from the legacy core program `TRFCHK` (`legacy/src/TRFCHK.cbl`).
With every rule below switched off, it returns the same decision, reason, fee and total
debit as `TRFCHK` for every request.

| | |
|---|---|
| Owner | payments-core |
| Runtime | Java 21, no framework (`com.sun.net.httpserver`) |
| Build | `docker build -f services/transfer-check/Dockerfile .` from the repository root (runs the unit and golden-master tests) |
| CI | `.github/workflows/transfer-check.yml` |
| Config | `PORT` (default 8080), `RULES_FILE` (default `/config/transfer-check-rules.properties`) |
| Live in | no cell yet: every cell is set to `legacy` in `deploy/cells.yaml` |

## API
Same records as the legacy online access (`legacy/scripts/serve.py`):
- `POST /trfchk`: TRFREQ records in the body, one per line; the reply holds one TRFRSP record per line.
  Layouts: `legacy/copybooks/TRFREQ.cpy` (in), `legacy/copybooks/TRFRSP.cpy` (out).
- `GET /health`: `ok`.

Every response carries `X-Served-By: transfer-check`.

**One difference from `TRFCHK`:** a request with a malformed record (not 107 bytes, a
non-digit in a numeric field, or a blank line) is rejected whole with `400`. `TRFCHK`
gives undefined results for those records. Well-formed records are never rejected.

## Rules that `TRFCHK` does not have
Each one is switched on or off per cell in `deploy/transfer-check-rules.properties`
(`<cell>.<rule>=on|off`). The service reads the file on every request and takes the
cell from `X-Cell`, so switching needs no deployment. Missing or unreadable means off.

| Rule | Ticket | What it does |
|---|---|---|
| `new-payee-cooling` | PAY-4 | A transfer that would be approved is returned as `HELD` / `NEW_PAYEE_COOLING` when it is the first to the payee (`REQ-PAYEE-TXN-CNT` = 0), the payee was added less than 24 hours ago (`REQ-PAYEE-AGE-HRS` < 24) and the amount in SGD before fee is above 2,000.00. Declines stay declines. Fee and total debit are filled in as usual. |

## Evidence that it matches `TRFCHK`
- `GoldenMasterTest` runs every input in `legacy/fixtures/input/` and compares the output
  byte for byte with `legacy/fixtures/expected/`. It writes `target/parity-report.md`.
- `deploy/scripts/parity.sh` brings the platform up, sends the same generated requests
  (`deploy/scripts/gen_trfreq.py`) to a cell on legacy and a cell on the service, and
  compares the replies, with every rule switched off.
- `NewPayeeCoolingTest` runs the golden master with the rule on against
  `src/test/resources/new-payee-cooling/`: the legacy output with only the matching
  approvals changed to `HELD`.

## Rollout and rollback
Traffic reaches this service only through the gateway's per-cell routing control
(`slices:` in `deploy/cells.yaml`). Set a cell's `transfer-check` to `service` to move it
here, or back to `legacy` to return it to `TRFCHK`. The gateway reads the file on every
request, so neither needs a deployment.
