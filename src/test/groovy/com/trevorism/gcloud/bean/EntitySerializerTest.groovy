package com.trevorism.gcloud.bean

import com.google.cloud.datastore.Entity
import com.google.cloud.datastore.Key
import com.trevorism.secure.Roles
import io.micronaut.http.HttpRequest
import io.micronaut.security.authentication.Authentication
import org.junit.jupiter.api.Test

class EntitySerializerTest {

    private static final String PROJECT = "test-project"

    @Test
    void testOnlyAuthReadsUserPasswordsAndSalts() {
        Entity user = entity("user", [username: "someone", password: "hash", salt: "pepper"])

        assert serializerFor(CredentialKindRule.AUTH_SERVICE_TYPE).serialize(user) == [id: 1L, username: "someone", password: "hash", salt: "pepper"]
        ["app", "user", null].each { String type ->
            assert serializerFor(type).serialize(user) == [id: 1L, username: "someone"]
        }
    }

    @Test
    void testAppSecretsAreWithheldWhateverTheirCase() {
        Entity app = entity("app", [clientId: "client", clientSecret: "hash", SALT: "pepper"])

        assert serializerFor("app").serialize(app) == [id: 1L, clientId: "client"]
        assert serializerFor(CredentialKindRule.AUTH_SERVICE_TYPE).serialize(app) == [id: 1L, clientId: "client", clientSecret: "hash", SALT: "pepper"]
    }

    @Test
    void testSecretsAreWithheldWithoutAnAuthenticatedRequest() {
        EntitySerializer unauthenticated = new EntitySerializer()
        unauthenticated.setRequest(HttpRequest.GET("/object/user/1"))
        Entity user = entity("user", [username: "someone", password: "hash"])

        assert unauthenticated.serialize(user) == [id: 1L, username: "someone"]
        assert new EntitySerializer().serialize(user) == [id: 1L, username: "someone"]
    }

    @Test
    void testOtherKindsKeepEveryProperty() {
        Entity widget = entity("widget", [password: "not a credential", salt: "table"])

        assert serializerFor("app").serialize(widget) == [id: 1L, password: "not a credential", salt: "table"]
    }

    private static EntitySerializer serializerFor(String type) {
        HttpRequest<?> request = HttpRequest.GET("/object/user/1")
        Map<String, Object> attributes = type ? [type: type] : [:]
        request.setAttribute("micronaut.AUTHENTICATION", Authentication.build("caller", [Roles.SYSTEM], attributes))
        EntitySerializer serializer = new EntitySerializer()
        serializer.setRequest(request)
        return serializer
    }

    private static Entity entity(String kind, Map<String, String> properties) {
        Entity.Builder builder = Entity.newBuilder(Key.newBuilder(PROJECT, kind, 1L).build())
        properties.each { String name, String value -> builder.set(name, value) }
        return builder.build()
    }
}
