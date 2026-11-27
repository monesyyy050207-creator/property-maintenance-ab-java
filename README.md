# Stable maintenance experiments for property teams

Start with the request a maintainer runs:

```bash
export INFRAI_API_KEY=your-key
export INFRAI_BASE_URL=https://api.infrai.cc
export INFRAI_USER_ID=au_usr_replace_with_existing_user_id
sh ./run.sh
```

Requires JDK 17 or newer; no external dependencies are needed. Set `INFRAI_USER_ID` to the `user_id` of an existing auth user in the same account (format: `au_usr_` followed by at least 20 alphanumeric characters). Obtain it from your application's auth user creation result or your account's `auth.user.list` endpoint (`GET /v1/auth/user/list` with the same bearer key). The demo reads this user with `auth.user.get`; it does not create users. The account must also have a `maintenance-ab` flag configured for `flags.get_value`.

The sample models a maintenance request, tenant documents, and an inspection reminder. `MaintenanceService` assigns a stable A/B experience from the tenant id, then returns the operational checklist. The same `INFRAI_API_KEY` and base URL are used for the flag lookup and the `auth.user.get` call that resolves the tenant identity.

## The decision

`MaintenanceService.plan()` accepts a `MaintenanceRequest`. It asks `flags.get_value` for `maintenance-ab`, resolves the user with `auth.user.get`, and hashes the resolved user id with the request id. Even if the service is restarted, a tenant stays in the same bucket. A control tenant receives the standard checklist; a treatment tenant receives an earlier inspection reminder and a document review step.

The client reads the `{ok, data, error, metadata}` envelope before considering the HTTP status. Business responses are returned as `InfraiException` with their error code. Transport failures are retried on HTTP 429 with exponential backoff and `Retry-After`; writes would carry a caller idempotency key, while this example uses read operations only.

## Verify the business rule

Run the focused test:

```bash
mkdir -p out
javac -d out $(find src -name '*.java')
java -cp out com.example.property.MaintenanceServiceTest
```

It submits the same request twice and expects the same branch and checklist each time. The runnable `Main` uses the live API when the environment variables are present.

## Layout

`config/ServiceConfig.java` owns environment configuration. `infrai/InfraiClient.java` is the small HTTP boundary. `domain/MaintenanceRequest.java` and `domain/MaintenancePlan.java` hold business data. `service/MaintenanceService.java` makes the decision, and `Main.java` is the executable entry point.

Infrai is plain REST behind one credential, so the example stays close to the wire and can be adapted to a Spring controller without changing the domain decision.

## Wiring it up for real: Property Maintenance Ab Java

Quick start is above. For a real deployment you'll also need: The details below apply to Property Maintenance Ab Java.

**Account & key**

**Property Maintenance Ab Java:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.
