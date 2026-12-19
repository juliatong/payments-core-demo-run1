# Modernisation standard

Applies to every change in the payments core.

**Terms.** A **slice** is the unit of migration: one business capability, moved end to end. A **cell** is the unit of rollout and rollback: an isolated copy of the stack serving its own share of customers (`deploy/cells.yaml`).

1. **Legacy programs take no new business rules.** Migrate the capability first, one slice at a time.
2. **A new service replaces a legacy program only with evidence:** the same output for every golden-master input in `legacy/fixtures/`, with any new rule switched off. The comparison report is attached to the pull request.
3. **Traffic moves cell by cell, behind a routing control**, so any cell can go back to the legacy program without a deployment.
4. **New behaviour can be switched off without a deployment.**
5. **A migration and a behaviour change never share a pull request.**
6. **Every pull request is a complete change record:** impact, test evidence, rollback, risk. Incomplete records are not reviewed.
