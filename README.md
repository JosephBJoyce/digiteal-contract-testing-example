# Digiteal × Pact — Consumer-Driven Contract Testing Demo

> **What is this?**  
> A working example of consumer-driven contract testing (CDCT) applied to Digiteal's
> [Verification of Payee (VoP) API](https://doc.digiteal.eu/docs/verification-of-payee-vop.md).
> It demonstrates how Pact and PactFlow eliminate the fear of breaking integrations
> when either side of an API changes — replacing slow, expensive end-to-end regression
> suites with fast, focused contract tests that run in CI.

---

## The problem this solves

Digiteal's VoP API is consumed by payment orchestration services, mobile apps, and
third-party integrators. Each of these consumers depends on a specific shape of the
VoP response (`MATCH`, `CLOSE_MATCH`, `NO_MATCH`, …). Without contract testing, the
only way to know a VoP API change hasn't broken a consumer is to run a full
end-to-end test suite that spins up every integrated service.

That suite is slow, brittle, and runs _after_ the change has already been merged.

**Contract testing moves the safety check earlier and makes it cheaper.**

---

## How Pact works (in 90 seconds)

```
┌─────────────────────────────────────────────────────────────────┐
│  CONSUMER SIDE  (payment-gateway-consumer)                      │
│                                                                 │
│  1. Write a Pact test describing the interactions you depend on │
│  2. Pact runs a mock server — no real Digiteal API needed       │
│  3. Test passes → Pact generates a contract file (JSON)         │
│  4. Contract is published to PactFlow                           │
└───────────────────────────┬─────────────────────────────────────┘
                            │ contract file
                            ▼
              ┌─────────────────────────┐
              │       PactFlow          │
              │  (contract registry +   │
              │   deployment matrix)    │
              └───────────┬─────────────┘
                          │ pacts to verify
                          ▼
┌─────────────────────────────────────────────────────────────────┐
│  PROVIDER SIDE  (digiteal-vop-provider)                         │
│                                                                 │
│  5. Provider CI fetches the contract from PactFlow              │
│  6. Pact replays each consumer interaction against the real app │
│  7. Results are published back to PactFlow                      │
│  8. `can-i-deploy` gate: ✅ safe to release / ❌ breaking change │
└─────────────────────────────────────────────────────────────────┘
```

The key insight: **the provider never has to run the consumer's full test suite**.
It only has to prove it can honour the specific interactions the consumer declared
it depends on.

---

## Repository structure

```
digiteal-contract-testing-example/
│
├── consumer/                          # payment-gateway-consumer (Spring Boot)
│   └── src/test/…/VopClientPactTest.java   ← the Pact consumer tests
│
├── provider/                          # digiteal-vop-provider (Spring Boot)
│   ├── src/main/…/VopController.java       ← VoP API implementation
│   └── src/test/…/VopProviderPactTest.java ← provider verification test
│
├── pacts/                             # pre-generated pact file (for browsing)
│   └── payment-gateway-consumer-digiteal-vop-provider.json
│
└── .github/workflows/
    ├── consumer.yml    ← test → publish pact → can-i-deploy → record deployment
    └── provider.yml    ← verify pact → publish results → can-i-deploy → record deployment
```

---

## The interactions captured in the contract

The consumer test file ([`VopClientPactTest.java`](consumer/src/test/java/eu/digiteal/demo/consumer/VopClientPactTest.java))
defines five interactions — one for each distinct behaviour the consumer depends on:

| Interaction | Provider state | Expected `vopMatchResult.result` |
|---|---|---|
| IBAN and name are an exact match | Alice Dupont registered to BE71096123456769 | `MATCH` |
| Name is a close match (nickname vs legal name) | Same IBAN, queried as "Al Dupont" | `CLOSE_MATCH` |
| Name does not match | Same IBAN, queried as "Bob Martin" | `NO_MATCH` |
| Bank hasn't joined the VoP scheme | LU IBAN, no access point | `NO_AP` |
| Malformed IBAN | Any state | HTTP 400 with `errorCode` |

Each interaction uses **flexible matching rules** (type matchers, regex matchers) rather
than exact values — so the contract isn't brittle against irrelevant field changes like
a bank's display name being updated.

---

## Trying it locally

### Prerequisites
- Java 17+
- Maven 3.8+
- A PactFlow account ([free trial at pactflow.io](https://pactflow.io)) — or use the
  open-source Pact Broker

### 1. Run the consumer tests (generates the pact file)

```bash
cd consumer
mvn test
# → target/pacts/payment-gateway-consumer-digiteal-vop-provider.json is created
```

### 2. Publish the pact to PactFlow

```bash
export PACT_BROKER_BASE_URL=https://your-org.pactflow.io
export PACT_BROKER_TOKEN=your-readonly-token

mvn pact:publish \
  -Dpact.broker.url=$PACT_BROKER_BASE_URL \
  -Dpact.broker.token=$PACT_BROKER_TOKEN \
  -Dpact.consumer.version=local-$(git rev-parse --short HEAD) \
  -Dpact.consumer.branch=main
```

### 3. Run the provider verification (fetches pact from PactFlow, verifies it)

```bash
cd ../provider

PACT_BROKER_BASE_URL=$PACT_BROKER_BASE_URL \
PACT_BROKER_TOKEN=$PACT_BROKER_TOKEN \
mvn test \
  -Dpact.verifier.publishResults=true \
  -Dpact.provider.version=local-$(git rev-parse --short HEAD) \
  -Dpact.provider.branch=main
```

### 4. Check can-i-deploy

```bash
# Using the Pact CLI (Docker)
docker run --rm \
  -e PACT_BROKER_BASE_URL=$PACT_BROKER_BASE_URL \
  -e PACT_BROKER_TOKEN=$PACT_BROKER_TOKEN \
  pactfoundation/pact-cli \
  broker can-i-deploy \
    --pacticipant payment-gateway-consumer \
    --version local-$(git rev-parse --short HEAD) \
    --to-environment production
```

---

## What `can-i-deploy` actually tells you

After both CI pipelines have run, PactFlow maintains a **contract matrix** —
a real-time record of which consumer versions have been verified against which
provider versions:

```
payment-gateway-consumer@abc1234 × digiteal-vop-provider@def5678 → ✅ VERIFIED
payment-gateway-consumer@abc1234 × digiteal-vop-provider@new999  → ⏳ PENDING
```

`can-i-deploy` queries this matrix and blocks a deployment if the target
environment would end up with an incompatible consumer-provider pair.

**Without Pact:** you find out a consumer breaks 20 minutes into an integration
test suite — or worse, in production.

**With Pact:** the provider's CI fails within seconds of the incompatible change
being pushed, the `can-i-deploy` gate blocks the deploy, and the consumer team
gets an automated notification before the change ever reaches staging.

---

## Setting up CI

Both workflows require two repository secrets:

| Secret | Value |
|---|---|
| `PACT_BROKER_BASE_URL` | `https://your-org.pactflow.io` |
| `PACT_BROKER_TOKEN` | A PactFlow API token with read/write access |

The provider workflow is also triggered by a PactFlow **webhook** whenever the
consumer publishes a new pact. This closes the feedback loop — the provider verifies
the new consumer pact immediately rather than waiting for its own scheduled build.

To create the webhook in PactFlow:
```
Event: contract_requiring_verification_published
URL:   https://api.github.com/repos/YOUR_ORG/YOUR_REPO/dispatches
Body:  { "event_type": "pact-changed" }
```

---

## Why Pact — and why now for Digiteal

The VoP regulation (EU Instant Payments Regulation, live Q1 2025) means Digiteal's
VoP API is now a compliance-critical integration for every PSP operating in the EU.
Payment services that consume this API **cannot afford integration surprises**.

Pact gives Digiteal's API team a way to:

1. **Know immediately** when a proposed API change breaks an existing consumer —
   before the change is merged, before QA, before staging.
2. **Evolve the API confidently** — add new fields, new `result` enum variants, or
   new error codes without needing to manually notify and coordinate with every consumer.
3. **Ship faster** — replace multi-day integration test cycles with a
   30-second CI gate that runs on every PR.
4. **Demonstrate compliance** — the PactFlow contract matrix is an audit trail of
   which API versions have been verified against which consumer versions and in which
   environments.

---

## Further reading

- [Pact documentation](https://docs.pact.io)
- [Pact JVM (Java) consumer guide](https://docs.pact.io/implementation_guides/jvm/consumer/junit5)
- [Pact JVM provider verification](https://docs.pact.io/implementation_guides/jvm/provider/junit5spring)
- [can-i-deploy deep dive](https://docs.pact.io/pact_broker/can_i_deploy)
- [PactFlow — hosted Pact Broker with BDCT support](https://pactflow.io)
- [Digiteal VoP API docs](https://doc.digiteal.eu/docs/verification-of-payee-vop.md)
