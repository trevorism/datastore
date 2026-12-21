package com.trevorism.gcloud.bean

import com.trevorism.secure.Permissions
import com.trevorism.secure.Roles
import io.micronaut.core.annotation.AnnotationMetadata
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.rules.SecurityRuleResult
import io.micronaut.web.router.RouteAttributes
import io.micronaut.web.router.UriRouteMatch
import org.junit.jupiter.api.Test
import reactor.core.publisher.Mono

import static org.junit.jupiter.api.Assertions.assertThrows

class CredentialKindRuleTest {

    private static final List<String> PLATFORM_ROLES = [Roles.ADMIN, Roles.SYSTEM, Roles.INTERNAL]
    private static final List<String> OUTSIDE_ROLES = [Roles.USER, Roles.TENANT_ADMIN, "Oauth2", null]

    @Test
    void testCallersOutsideThePlatformCannotReachCredentialKinds() {
        ["user", "app", "handoffcode", "forgotpasswordlink", "User"].each { kind ->
            OUTSIDE_ROLES.each { role ->
                assert CredentialKindRule.refuses(kind, role, "user", true)
                assert CredentialKindRule.refuses(kind, role, "user", false)
            }
        }
    }

    @Test
    void testPlatformCallersReadUsersAndApps() {
        ["user", "app"].each { kind ->
            PLATFORM_ROLES.each { role ->
                assert !CredentialKindRule.refuses(kind, role, "app", true)
            }
        }
    }

    @Test
    void testOnlyAuthWritesUsersAndApps() {
        ["user", "app", "App"].each { kind ->
            PLATFORM_ROLES.each { role ->
                ["app", "user", null].each { type ->
                    assert CredentialKindRule.refuses(kind, role, type, false)
                }
            }
            assert !CredentialKindRule.refuses(kind, Roles.SYSTEM, CredentialKindRule.AUTH_SERVICE_TYPE, false)
        }
    }

    @Test
    void testOnlyAuthReachesHandoffCodes() {
        PLATFORM_ROLES.each { role ->
            assert CredentialKindRule.refuses("handoffcode", role, "app", true)
            assert CredentialKindRule.refuses("HandoffCode", role, null, false)
        }
        assert !CredentialKindRule.refuses("handoffcode", Roles.SYSTEM, CredentialKindRule.AUTH_SERVICE_TYPE, true)
        assert !CredentialKindRule.refuses("handoffcode", Roles.SYSTEM, CredentialKindRule.AUTH_SERVICE_TYPE, false)
    }

    @Test
    void testPlatformCallersStillManageForgotPasswordLinks() {
        PLATFORM_ROLES.each { role ->
            assert !CredentialKindRule.refuses("forgotpasswordlink", role, "user", true)
            assert !CredentialKindRule.refuses("forgotpasswordlink", role, "user", false)
        }
    }

    @Test
    void testOtherKindsAreLeftToTheSecureAnnotation() {
        assert !CredentialKindRule.refuses("comment", Roles.USER, "user", false)
        assert !CredentialKindRule.refuses(null, Roles.USER, "user", false)
    }

    @Test
    void testOnlyRoutesDeclaringReadPermissionAreReadOnly() {
        assert CredentialKindRule.isReadOnly(routeFor("user", Permissions.READ))
        [Permissions.CREATE, Permissions.UPDATE, Permissions.DELETE, "RU", "", null].each { permissions ->
            assert !CredentialKindRule.isReadOnly(routeFor("user", permissions))
        }
        assert !CredentialKindRule.isReadOnly(null)
    }

    @Test
    void testCheckRejectsAUserReadingTheUserKind() {
        assert resultFor(requestFor("user", Permissions.READ), Roles.USER, "user") == SecurityRuleResult.REJECTED
    }

    @Test
    void testCheckDefersForAnAppReadingTheUserKind() {
        assert resultFor(requestFor("user", Permissions.READ), Roles.SYSTEM, "app") == SecurityRuleResult.UNKNOWN
    }

    @Test
    void testCheckRejectsAnAppWritingTheUserKind() {
        assert resultFor(requestFor("user", Permissions.CREATE), Roles.SYSTEM, "app") == SecurityRuleResult.REJECTED
    }

    @Test
    void testCheckDefersForAuthWritingTheUserKind() {
        assert resultFor(requestFor("user", Permissions.CREATE), Roles.SYSTEM, CredentialKindRule.AUTH_SERVICE_TYPE) == SecurityRuleResult.UNKNOWN
    }

    @Test
    void testCheckDefersForRoutesWithoutAKind() {
        assert resultFor(HttpRequest.GET("/ping"), Roles.USER, "user") == SecurityRuleResult.UNKNOWN
    }

    @Test
    void testRuleRunsBeforeTheSharedSecurityRule() {
        assert new CredentialKindRule().order < -1000
    }

    @Test
    void testOnlyAuthSeesUserAndAppSecrets() {
        [["user", "password"], ["user", "salt"], ["app", "clientsecret"], ["app", "salt"], ["User", "Password"], ["APP", "clientSecret"]].each { String kind, String property ->
            assert CredentialKindRule.withholds(kind, property, "app")
            assert CredentialKindRule.withholds(kind, property, null)
            assert !CredentialKindRule.withholds(kind, property, CredentialKindRule.AUTH_SERVICE_TYPE)
        }
    }

    @Test
    void testOtherPropertiesAndKindsAreNotWithheld() {
        [["user", "username"], ["user", "clientsecret"], ["app", "password"], ["forgotpasswordlink", "salt"], ["widget", "password"], ["user", null], [null, null]].each { String kind, String property ->
            assert !CredentialKindRule.withholds(kind, property, "app")
        }
    }

    @Test
    void testNoCallerQueriesBySecrets() {
        HttpStatusException refusal = assertThrows(HttpStatusException, () -> CredentialKindRule.requireQueryable("User", "SALT"))

        assert refusal.status == HttpStatus.FORBIDDEN
        CredentialKindRule.requireQueryable("user", "username")
        CredentialKindRule.requireQueryable("widget", "password")
    }

    private static UriRouteMatch routeFor(String kind, String permissions) {
        AnnotationMetadata metadata = [stringValue: { Class annotation, String member -> Optional.ofNullable(permissions) }] as AnnotationMetadata
        return [getVariableValues: { [kind: kind] }, getAnnotationMetadata: { metadata }] as UriRouteMatch
    }

    private static HttpRequest<?> requestFor(String kind, String permissions) {
        HttpRequest<?> request = HttpRequest.GET("/object/${kind}")
        RouteAttributes.setRouteMatch(request, routeFor(kind, permissions))
        return request
    }

    private static SecurityRuleResult resultFor(HttpRequest<?> request, String role, String type) {
        Authentication authentication = [getRoles: { [role] }, getAttributes: { [type: type] }] as Authentication
        return Mono.from(new CredentialKindRule().check(request, authentication)).block()
    }
}
