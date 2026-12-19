# transfer-check

New service for the **transfer-check slice**. It takes over from the legacy
program `TRFCHK`, with the same contract: `TRFREQ` records in, `TRFRSP` records out
(layouts in `legacy/copybooks/`).

Which cells it serves is set in `deploy/cells.yaml`.
