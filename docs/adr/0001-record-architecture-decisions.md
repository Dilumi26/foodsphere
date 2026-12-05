# 0001. Record architecture decisions as ADRs

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
FoodSphere involves many technology and design choices made by a two-person team over many months. Without a record, the reasons are forgotten, decisions get re-argued, and we cannot explain them in reviews or job interviews.

## Decision
We will record every significant decision as a short Architecture Decision Record in `docs/adr/`, numbered in order, using the template in [README.md](README.md). ADRs are never deleted; a changed decision gets a new ADR that supersedes the old one.

## Consequences
- The "why" behind the architecture is always available to both of us and to reviewers.
- Writing an ADR forces us to compare alternatives before committing.
- Small overhead per decision; trivial choices do not need an ADR.

## Alternatives considered
- **No written record:** fastest, but reasons are lost.
- **A wiki outside the repo:** drifts out of date and is not reviewed with code.
