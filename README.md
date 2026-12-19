# Payments core

Core transfer processing for all customer channels.

| Path | What it is |
|---|---|
| `legacy/` | Core batch programs (COBOL). `TRFCHK` is the transfer check; `STMTGEN` builds statement summaries. |
| `legacy/fixtures/` | Golden-master inputs and the legacy outputs recorded from them. |
| `gateway/routes.yaml` | Which channel endpoint calls which backend. |
| `services/` | Non-core services that sit beside the payments core. |
| `cells/` | New cell-based services (see `docs/modernisation-standard.md`). |

## Run the legacy transfer check

```sh
legacy/scripts/run-fixtures.sh            # build, run every fixture, compare with expected
docker run --rm -v "$PWD:/w" payments-core/legacy:local TRFCHK /w/in.dat /w/out.dat
```

Record layouts are in `legacy/copybooks/` (`TRFREQ` in, `TRFRSP` out).
