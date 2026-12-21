package com.trevorism.gcloud.bean

import com.google.cloud.datastore.Datastore
import com.google.cloud.datastore.Entity
import com.google.cloud.datastore.Key
import com.google.cloud.datastore.KeyFactory
import com.google.cloud.datastore.QueryResults
import com.google.gson.Gson
import com.trevorism.secure.Roles
import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Property
import io.micronaut.context.annotation.Replaces
import io.micronaut.context.annotation.Requires
import io.micronaut.http.HttpRequest
import io.micronaut.runtime.server.EmbeddedServer
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.filters.AuthenticationFetcher
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import jakarta.inject.Singleton
import org.junit.jupiter.api.Test
import org.reactivestreams.Publisher
import reactor.core.publisher.Mono

import java.net.http.HttpClient
import java.net.http.HttpRequest as OutgoingRequest
import java.net.http.HttpResponse

@MicronautTest
@Property(name = "spec.name", value = "CredentialSecretsHttpTest")
class CredentialSecretsHttpTest {

    static final String CALLER_TYPE_HEADER = "X-Caller-Type"

    @Inject
    EmbeddedServer server

    @Test
    void testAuthReadsWholeUserRecords() {
        HttpResponse<String> response = send("GET", "/object/user/1", CredentialKindRule.AUTH_SERVICE_TYPE)

        assert response.statusCode() == 200
        assert propertyNames(response.body()) == ["id", "username", "password", "salt"] as Set
    }

    @Test
    void testOtherPlatformCallersReadUserRecordsWithoutSecrets() {
        HttpResponse<String> record = send("GET", "/object/user/1", "app")
        HttpResponse<String> filtered = send("POST", "/filter/user", "app", '{"simpleFilters":[{"field":"username","operator":"=","value":"someone"}]}')

        assert record.statusCode() == 200
        assert propertyNames(record.body()) == ["id", "username"] as Set
        assert filtered.statusCode() == 200
        assert new Gson().fromJson(filtered.body(), List).collect { Map match -> match.keySet() } == [["id", "username"] as Set]
    }

    @Test
    void testNoCallerFiltersOrSortsUsersBySecrets() {
        HttpResponse<String> filtered = send("POST", "/filter/user", CredentialKindRule.AUTH_SERVICE_TYPE, '{"simpleFilters":[{"field":"password","operator":">","value":"a"}]}')
        HttpResponse<String> sorted = send("POST", "/sort/user", CredentialKindRule.AUTH_SERVICE_TYPE, '{"sorts":[{"field":"salt"}]}')

        assert filtered.statusCode() == 403
        assert sorted.statusCode() == 403
    }

    private HttpResponse<String> send(String method, String path, String callerType, String body = null) {
        OutgoingRequest request = OutgoingRequest.newBuilder(server.URI.resolve(path))
                .header(CALLER_TYPE_HEADER, callerType)
                .header("Content-Type", "application/json")
                .method(method, body ? OutgoingRequest.BodyPublishers.ofString(body) : OutgoingRequest.BodyPublishers.noBody())
                .build()
        return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())
    }

    private static Set<String> propertyNames(String json) {
        return new Gson().fromJson(json, Map).keySet()
    }
}

@Singleton
@Requires(property = "spec.name", value = "CredentialSecretsHttpTest")
class CallerTypeHeaderFetcher implements AuthenticationFetcher<HttpRequest<?>> {

    @Override
    Publisher<Authentication> fetchAuthentication(HttpRequest<?> request) {
        String type = request.headers.get(CredentialSecretsHttpTest.CALLER_TYPE_HEADER)
        if (!type) {
            return Mono.empty()
        }
        return Mono.just(Authentication.build("caller", [Roles.SYSTEM], [issuer: "https://trevorism.com", type: type]))
    }

    @Override
    int getOrder() {
        return -2000
    }
}

@Factory
@Requires(property = "spec.name", value = "CredentialSecretsHttpTest")
class InMemoryUserDatastoreFactory {

    @Singleton
    @Replaces(DatastoreClientCache)
    DatastoreClientCache datastoreClientCache() {
        Entity user = Entity.newBuilder(Key.newBuilder("test-project", "user", 1L).build())
                .set("username", "someone").set("password", "hash").set("salt", "pepper").build()
        Datastore datastore = [newKeyFactory: { new KeyFactory("test-project") },
                               get          : { Key key -> user },
                               run          : { query -> [user].iterator() as QueryResults }] as Datastore
        return new DatastoreClientCache({ String namespace -> datastore })
    }
}
