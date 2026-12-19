# Modernisation standard

Applies to every change in the payments core.

1. **Legacy programs take no new business rules.** New rules ship in a cell under `cells/`.
2. **A cell replaces a legacy program only with evidence.** Before traffic moves, the cell must produce the same output as the legacy program for every golden-master input in `legacy/fixtures/`, with any new rule switched off. The comparison report is attached to the pull request.
3. **Traffic moves behind a routing control**, so it can go back to the legacy program without a deployment.
4. **New behaviour can be switched off without a deployment.**
5. **A migration and a behaviour change never share a pull request.**
6. **Every pull request is a complete change record:** impact, test evidence, rollback, risk. Incomplete records are not reviewed.
