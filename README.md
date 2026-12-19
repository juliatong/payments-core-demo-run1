# Payments core

Core transfer processing for all customer channels.

**Two terms used throughout:**
- **Slice:** the unit of migration. One business capability, moved from the legacy core to a new service end to end (for example, the transfer check).
- **Cell:** the unit of rollout and rollback. An isolated copy of the stack serving its own share of customers. A migrated slice goes live one cell at a time, and any cell can be sent back to legacy on its own.

| Path | What it is |
|---|---|
| `legacy/` | Core batch programs (COBOL). `TRFCHK` is the transfer check; `STMTGEN` builds statement summaries. |
| `legacy/fixtures/` | Golden-master inputs and the legacy outputs recorded from them. |
| `gateway/` | API gateway. `routes.yaml` says which channel endpoint calls which backend. |
| `services/` | Modern services. `statements` is live in every cell. |
| `deploy/` | The cells (`cells.yaml`) and a local copy of the platform (`docker-compose.yml`). |

## Run it

```sh
deploy/scripts/smoke.sh                   # whole platform: gateway, legacy core, statements
```

### Legacy transfer check on its own

```sh
legacy/scripts/run-fixtures.sh            # build, run every fixture, compare with expected
docker run --rm -v "$PWD:/w" payments-core/legacy:local TRFCHK /w/in.dat /w/out.dat
```

Record layouts are in `legacy/copybooks/` (`TRFREQ` in, `TRFRSP` out).

Owner: payments-core.
