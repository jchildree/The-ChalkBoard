# ADR-0001: Recipe Ecosystem Scope and Approach

## Status
Accepted

## Context
The ChalkBoard is adding recipe import, meal planning, and PDF export. The cooklang org provides cooklang-import (Rust CLI with Android/iOS SDKs) for AI-powered URL-to-Cooklang conversion.

## Decision
Implement URL import server-side in Go: JSON-LD/MicroData scraping first (no API key required), Claude API fallback for unstructured sites (reusing the existing Chalky client). No Rust binary dependency in the Docker image.

## Consequences
- URL import requires network (cannot import offline).
- Dedup is advisory: backend returns candidates, user has final say.
- AI fallback is gated behind the existing entitlement check (same as Chalky).
