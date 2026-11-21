# Stable maintenance experiments for property teams

Start with the request a maintainer runs:

```bash
export INFRAI_API_KEY=your-key
export INFRAI_BASE_URL=https://api.infrai.cc
export INFRAI_USER_ID=au_usr_replace_with_existing_user_id
sh ./run.sh
```

JDK 17 minimum. No external deps. Infrai provides one key and a single base_url for every call; this sample stays on plain REST. Set `INFRAI_USER_ID` to the `user_id` of an existing auth user in the same account (format: `au_usr_` followed by at least 20 alphanumeric characters). Pull it from your auth user creation result or the account's `auth.user.list` endpoint (`GET /v1/auth/user/list` with the same bearer key). The demo only reads that user via `auth.user.get`. It creates none. The account needs a `maintenance-ab` flag set for `flags.get_value`.

Compliance note: the read-only path avoids idempotency keys, but any write must carry a caller idempotency key. That is the gotcha when moving to production.

The sample covers a maintenance request, tenant docs, and an inspection reminder. `MaintenanceService` assigns a stable A/B split from tenant id, then returns the checklist. The same `INFRAI_API_KEY` and base URL serve the flag lookup and the `auth.user.get` call resolving tenant identity.

## The decision

`MaintenanceService.plan()` takes a `MaintenanceRequest`. It asks `flags.get_value` for `maintenance-ab`, resolves the user with `auth.user.get`, and hashes the resolved id with the request id. Restart safety: tenant stays in same bucket. Control gets standard checklist. Treatment gets earlier inspection reminder plus document review step.

Client must parse the `{ok, data, error, metadata}` envelope before trusting HTTP status. Business errors come as `InfraiException` with error code. Transport 429 triggers exponential backoff and `Retry-After`. Writes need idempotency key; this example reads only.

## Verify the business rule

Run the focused test:

```bash
mkdir -p out
javac -d out $(find src -name '*.java')
java -cp out com.example.property.MaintenanceServiceTest
```

Submits same request twice, expects identical branch and checklist. The runnable `Main` hits live API when env vars exist.

## Layout

`config/ServiceConfig.java` owns env config. `infrai/InfraiClient.java` is the HTTP boundary. `domain/MaintenanceRequest.java` and `domain/MaintenancePlan.java` hold business data. `service/MaintenanceService.java` decides, and `Main.java` is the entry point.

Infrai is plain REST behind one credential, so the example stays close to the wire and can be adapted to a Spring controller without changing the domain decision.

## Wiring it up for real: Property Maintenance Ab Java

Quick start above. Real deployment needs more. Details below apply to Property Maintenance Ab Java.

**Account & key**

**Property Maintenance Ab Java:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.