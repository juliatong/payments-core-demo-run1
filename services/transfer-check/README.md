# transfer-check

The transfer check, migrated from the legacy core program `TRFCHK` (`legacy/src/TRFCHK.cbl`).
It returns the same decision, reason, fee and total debit as `TRFCHK` for every request.

| | |
|---|---|
| Owner | payments-core |
| Runtime | Java 21, no framework (`com.sun.net.httpserver`) |
| Build | `docker build -f services/transfer-check/Dockerfile .` from the repository root (runs the unit and golden-master tests) |
| CI | `.github/workflows/transfer-check.yml` |
| Config | `PORT` (default 8080) |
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

## Evidence that it matches `TRFCHK`
- `GoldenMasterTest` runs every input in `legacy/fixtures/input/` and compares the output
  byte for byte with `legacy/fixtures/expected/`. It writes `target/parity-report.md`.
- `deploy/scripts/parity.sh` brings the platform up, sends the same generated requests
  (`deploy/scripts/gen_trfreq.py`) to a cell on legacy and a cell on the service, and
  compares the replies.

## Rollout and rollback
Traffic reaches this service only through the gateway's per-cell routing control
(`slices:` in `deploy/cells.yaml`). Set a cell's `transfer-check` to `service` to move it
here, or back to `legacy` to return it to `TRFCHK`. The gateway reads the file on every
request, so neither needs a deployment.
