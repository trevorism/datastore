package com.trevorism.gcloud.bean

import io.micronaut.http.HttpMethod
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import io.micronaut.web.router.Router
import io.micronaut.web.router.UriRouteMatch
import jakarta.inject.Inject
import org.junit.jupiter.api.Test

@MicronautTest
class CredentialKindRuleRoutesTest {

    @Inject
    Router router

    @Test
    void testDatastoreReadRoutesAreReadOnly() {
        [[HttpMethod.GET, "/object/user"], [HttpMethod.GET, "/object/user/1"], [HttpMethod.POST, "/filter/user"],
         [HttpMethod.POST, "/page/user"], [HttpMethod.POST, "/sort/user"], [HttpMethod.GET, "/all/user"]].each { HttpMethod method, String path ->
            assert CredentialKindRule.isReadOnly(userKindRoute(method, path))
        }
    }

    @Test
    void testDatastoreWriteRoutesAreNotReadOnly() {
        [[HttpMethod.POST, "/object/user"], [HttpMethod.PUT, "/object/user/1"], [HttpMethod.DELETE, "/object/user/1"]].each { HttpMethod method, String path ->
            assert !CredentialKindRule.isReadOnly(userKindRoute(method, path))
        }
    }

    private UriRouteMatch userKindRoute(HttpMethod method, String path) {
        UriRouteMatch route = router.route(method, path).orElseThrow()
        assert route.variableValues.get("kind") == "user"
        return route
    }
}
