# Change request: ElectroCo API v2

| | v1 | v2 |
|---|---|---|
| Field names | `meterNumber`, `amount`, `reference`, `status` | `meter_no`, `amount_piasters`, `request_ref`, `state` |
| Amounts | Pounds, `"350.00"` | Piasters, `35000` |
| Signature | None | `X-Signature`: HMAC-SHA256 of timestamp, method, path and body |
| Paths | `/v1/bills`, `/v1/payments` | `/v2/invoices`, `/v2/payments` |

## Files of the change

| File | Change |
|---|---|
| `integration/electroco/ElectroCoV2Adapter.java` | New |
| `integration/electroco/ElectroCoV1Adapter.java` | One annotation, so that only one version is active |
| `application.properties` | `paylink.billers.electroco.api-version` and `.secret` |
| `docker-compose.yml`, `.env.example` | The same two values for Docker |
| `BillerAdaptersTest`, `MockBillerServer` (tests only) | v2 in the mock and in the tests |

No file changed in accounts, catalog, payment, fees, fraud, notification or reconciliation.

**To add as proof:** when you commit this change separately, paste the output of `git show --stat <commit>` here.

## How it is checked

- `BillerAdaptersTest.electroCoV1AndV2GiveTheSameResults` runs the same steps against both versions.
- `electroCoV2RefusesAWrongSignature` shows that a rejected signature is not treated as a refused payment.
- Going back to v1 needs no new build: set `ELECTROCO_API_VERSION=v1` and restart.

## Details worth knowing

- `toPiasters` uses `longValueExact`. An amount with half a piaster stops with an error instead of being rounded silently.
- The settlement file of v2 is also in piasters. The adapter converts it, so reconciliation still sees pounds.
