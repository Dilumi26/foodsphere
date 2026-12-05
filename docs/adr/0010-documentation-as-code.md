# 0010. Keep documentation as Markdown in the repository

- **Status:** Accepted
- **Date:** 2026-11-29

## Context
Documentation kept in Word files or external tools drifts away from the code and is rarely reviewed. Reviewers and employers look at the GitHub repository.

## Decision
All project documentation (README, SRS, architecture, ADRs, progress, contributing and onboarding guides) is Markdown in the repository. Diagrams use **Mermaid**, which GitHub renders. Documentation changes go into the **same pull request** as the code they describe. PDFs or web pages are generated from the Markdown when needed and never committed.

## Consequences
- Docs are versioned, reviewed and visible on GitHub with the code.
- One source of truth; history shows when and why a requirement changed.
- Writing Markdown and Mermaid is a small learning step.

## Alternatives considered
- **Word / Google Docs:** familiar, but disconnected from code review and history.
- **Confluence or Notion:** good for large teams, but outside the repository and not visible to reviewers.
