# ADR-0004 Subscriber Timer Push

## Status

Proposed

## Context

When a cook-mode countdown timer finishes, only the local device receives a
notification. Subscriber-tier households expect all family devices to be
notified simultaneously so anyone nearby can respond.

## Decision

Not decided. This ADR records the shape of the problem for a future session.

## Consequences

Implementing cross-device push requires:

- FCM integration in the Android and iOS clients
- Push token storage per device in the Go backend (household-scoped)
- A household-scoped push endpoint that fans out to all registered tokens
- Subscriber entitlement check before sending

The in-app countdown and local notification from Plan 46 remain the baseline
for all tiers. Subscriber push is additive and does not change that baseline.
