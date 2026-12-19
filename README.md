# Payments core

Core transfer processing for all customer channels.

**Two terms used throughout:**
- **Slice:** the unit of migration. One business capability, moved from the legacy core to a new service end to end (for example, the transfer check).
- **Cell:** the unit of rollout and rollback. An isolated copy of the stack serving its own share of customers. A migrated slice goes live one cell at a time, and any cell can be sent back to legacy on its own.

| Path | What it is |
|---|---|
| `legacy/` | Core batch programs (COBOL). `TRFCHK` is the transfer check; `STMTGEN` builds statement summaries. |
| `legacy/fixtures/` | Golden-master inputs and the legacy outputs recorded from them. |
| `gateway/routes.yaml` | Which channel endpoint calls which backend. |
| `services/` | Services beside the legacy core, including new services that take over legacy slices. |
| `deploy/cells.yaml` | The cells, and per cell whether each slice runs on legacy or the new service. |

## Run the legacy transfer check

```sh
legacy/scripts/run-fixtures.sh            # build, run every fixture, compare with expected
docker run --rm -v "$PWD:/w" payments-core/legacy:local TRFCHK /w/in.dat /w/out.dat
```

Record layouts are in `legacy/copybooks/` (`TRFREQ` in, `TRFRSP` out).
