# 3.9.1

Type-check the Datastore client setup, `DatastoreRepository` and `EntityList` at compile time, so a
google-cloud-datastore upgrade that removes or renames a method there fails the build instead of failing at runtime.
The query services stay dynamic because Groovy's type checker cannot follow the SDK's self-typed query builders. No
runtime change.

# 3.9.0

Upgrade to Micronaut platform 5.2.11 and run controllers on virtual threads (`thread-selection: AUTO`), so a slow
downstream call no longer holds up other requests on the instance. Use micronaut-security-utils 4.1.0: a request whose
token arrives while a new instance is still loading the published key set waits for it instead of being rejected with
401.

# 3.8.0

Keep the instance inside its 384 MiB memory limit, which it exceeded 14 times in 30 days, each time failing in-flight
requests and forcing a cold start of the hub every service calls. The heap was already capped at about 125 MiB, so the
growth was outside it: direct buffers are now capped at 48 MiB and the JIT compiles with C1 only, keeping compiled code
small and startup shorter. The JVM logs its effective flags at startup.

# 3.7.0

Trust only auth's published key set for access tokens (micronaut-security-utils 4.0.0): tokens signed with the former
shared HS512 key are refused, and the key set loads at startup and refreshes in the background, so requests never fetch
keys themselves.

# 3.6.0

Verify access tokens with the shared `TokenVerifier` (micronaut-security-utils 3.4.1): RS256 tokens signed by a key in
auth's published key set are accepted alongside legacy HS512 tokens, which still need `signingKey`.

# 3.5.0

Leave the password hash and salt out of `user` records, and the client-secret hash and salt out of `app` records, for every caller except the auth service's own token. Admin, system apps and internal tokens keep reading the rest of each record. Refuse any filter or sort on those properties with 403, whoever asks.

# 3.4.0

Accept writes to `user` and `app`, and any request for `handoffcode`, only from the auth service's own token. Admin, system apps and internal tokens keep reading `user` and `app` and keep managing `forgotpasswordlink`. A route counts as a read only when its `@Secure` permission is exactly `R`.

# 3.3.1

Limit reading a kind across every namespace (`GET /all/{kind}`) to callers outside any tenant. A tenant app's token is refused with 403, whatever audience it carries.

# 3.3.0

Refuse the credential kinds (`user`, `app`, `handoffcode`, `forgotpasswordlink`) to every caller except admin, system apps and internal tokens. Other kinds keep their existing checks.

# 3.2.2

Pin the datastore client to the HTTP transport. Version 3.x of the client library switched the default to gRPC, whose netty direct-memory pools and thread pools pushed the F1 instance past its 384 MiB limit after roughly 100 requests. Also route the cross-namespace read through the shared client cache instead of creating unclosed clients per call.

# 3.2.1

Reuse one datastore client per tenant namespace instead of creating a new client on every request. Fixes instances running out of memory after roughly 100 requests.

# 3.2.0

Remove warmup endpoint. Update the cloud datastore dependency.

# 3.1.0

Fix simple date format issue, and large list/map serialization issue. Update dependencies.

# 3.0.0 

Found the issue with metric tracing and have removed it. This should stop the noisy errors in the logs.

# 2.9.1

Attempting to stop metric tracing which is erroring and noisy.

# 2.9.0

Upgrade to Micronaut 5 and Java 25.

# 2.8.0

Update dependencies and fix always on for this API.

# 2.7.0

Attempting always on for this API.

# 2.6.2

Add authorize audience to all controller.

# 2.6.1

Update dependencies.

# 2.6.0

Add fine grained permissions to endpoints.

# 2.5.0

Add deploy and acceptance test events

# 2.4.0

Update micronaut and dependency versions. Fix a bug with the sort controller.

# 2.3.0

Update micronaut and dependency versions

# 2.2.0

Add an `all` controller, which allows visibility into data across tenants for administrative operations.

# 2.1.0

Enable multi-tenancy

# 2.0.0

Move to micronaut, java 17. Change the host to https://datastore.data.trevorism.com

# 1.6.0

Update to github actions

# 1.5.0

Added object endpoints to match api. We will transition to object in version 2.0.0 as it fits the data.trevorism.com interface pattern.
Implemented native filtering, sorting, and paging

# 1.4.0

Reimplemented datastore to use latest google library. Made performance improvements.

# 1.3.1

Made https a requirement

# 1.3.0

Completed security model
