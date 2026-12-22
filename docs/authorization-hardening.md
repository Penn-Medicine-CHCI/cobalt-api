# Authorization hardening

Privileged operations authorize the caller and the target before modifying records or issuing uploads. Authentication alone does not grant administration rights.

| Operation | Required access |
| --- | --- |
| Example SAML simulator | Local environment, real authentication disabled, and an explicitly marked test account with the expected institution and SSO source |
| Cache inspection/invalidation and maintenance | Authenticated administrator; provider sync additionally requires a provider at that administrator's institution |
| Test exception and mock incident reset | Local environment and administrator |
| Content administration and uploads | Administrator plus `CONTENT_ADMIN`; ownership for edits/deletion/publication/expiration; sharing eligibility for institutional additions |
| Group-session approval/status changes | Administrator plus `GROUP_SESSION_ADMIN` at the session's institution |
| Care-resource notes and deletion | Administrator or `MHIC_RESOURCE_MANAGER`, with a target associated with the caller's institution |
| Referral-packet locations | Administrator or MHIC authorized for the parent patient order at the same institution; added locations must be available there |
| Followup creation | Patient and provider at the caller's institution, plus administrator/MHIC access or permission to manage the provider's calendar |
| Study check-in actions | The participant, with matching institution and route study |
| Study recording preferences | The participant or an explicit `STUDY_ADMIN` at the same institution |
| Page section/row reordering | Page administration access and every supplied item belonging to the authorized parent and institution |

Submitters and facilitators can continue editing eligible group-session drafts. They cannot approve those submissions. Calendar managers can create followups; calendar viewers cannot.

Page reorder requests derive their parent and institution from the route and session. Invalid mixed batches are rejected before any ordering changes. Referral-packet reordering and renumbering operate only on the authorized packet.

## API change

Provider sync is now **`POST /system/epic/sync-provider`** with the existing `providerId` and `date` query parameters. GET no longer matches this operation. Maintenance callers must supply an authenticated administrator session.

## Regression tests

Run the routing/session and permission-policy tests with Java 17:

```sh
mvn -Dtest=SamlResourceAuthorizationTests,SystemResourceAuthorizationTests,AuthorizationServiceTests test
```

Run the persisted-state regression tests against a PostgreSQL administrator that can create disposable databases:

```sh
mvn -Dtest=AuthorizationMutationTests test
```

`DisposablePostgresTestExecutor` defaults to the local Docker PostgreSQL administrator on port 5501. Override `cobalt.test.postgres.adminUrl`, `cobalt.test.postgres.adminUsername`, and `cobalt.test.postgres.adminPassword` for a different local test server. Every test creates and drops its own database. These tests use a minimal synthetic schema and real service writes; they do not start the application or contact external services.

Coverage includes denied calls leaving persisted records unchanged, allowed administrator/owner/delegate operations, capability mismatches, cross-institution targets, forged parent/institution fields, and packet ordering isolation. Cloud upload issuance and presentation dependencies are mocked. The complete application integration suite still uses the normal Localstack/PostgreSQL/Redis setup described in the main README.
