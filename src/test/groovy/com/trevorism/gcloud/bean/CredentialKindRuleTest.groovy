package com.trevorism.gcloud.bean

import com.trevorism.secure.Roles
import io.micronaut.http.HttpRequest
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.rules.SecurityRuleResult
import io.micronaut.web.router.RouteAttributes
import io.micronaut.web.router.UriRouteMatch
import org.junit.jupiter.api.Test
import reactor.core.publisher.Mono

class CredentialKindRuleTest {

    @Test
    void testCallersOutsideThePlatformCannotReachCredentialKinds() {
        ["user", "app", "handoffcode", "forgotpasswordlink", "User"].each { kind ->
            [Roles.USER, Roles.TENANT_ADMIN, "Oauth2", null].each { role ->
                assert CredentialKindRule.refuses(kind, role)
            }
        }
    }

    @Test
    void testPlatformCallersReachCredentialKinds() {
        [Roles.ADMIN, Roles.SYSTEM, Roles.INTERNAL].each { role ->
            assert !CredentialKindRule.refuses("user", role)
        }
    }

    @Test
    void testOtherKindsAreLeftToTheSecureAnnotation() {
        assert !CredentialKindRule.refuses("comment", Roles.USER)
        assert !CredentialKindRule.refuses(null, Roles.USER)
    }

    @Test
    void testCheckRejectsAUserReadingTheUserKind() {
        assert resultFor(requestForKind("user"), Roles.USER) == SecurityRuleResult.REJECTED
    }

    @Test
    void testCheckDefersForAnAppReadingTheUserKind() {
        assert resultFor(requestForKind("user"), Roles.SYSTEM) == SecurityRuleResult.UNKNOWN
    }

    @Test
    void testCheckDefersForRoutesWithoutAKind() {
        assert resultFor(HttpRequest.GET("/ping"), Roles.USER) == SecurityRuleResult.UNKNOWN
    }

    @Test
    void testRuleRunsBeforeTheSharedSecurityRule() {
        assert new CredentialKindRule().order < -1000
    }

    private static HttpRequest<?> requestForKind(String kind) {
        HttpRequest<?> request = HttpRequest.GET("/object/${kind}")
        RouteAttributes.setRouteMatch(request, [getVariableValues: { [kind: kind] }] as UriRouteMatch)
        return request
    }

    private static SecurityRuleResult resultFor(HttpRequest<?> request, String role) {
        Authentication authentication = [getRoles: { [role] }] as Authentication
        return Mono.from(new CredentialKindRule().check(request, authentication)).block()
    }
}
