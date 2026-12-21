package com.trevorism.gcloud.bean

import com.trevorism.secure.Permissions
import com.trevorism.secure.Roles
import com.trevorism.secure.Secure
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpStatus
import io.micronaut.http.exceptions.HttpStatusException
import io.micronaut.security.authentication.Authentication
import io.micronaut.security.rules.SecurityRule
import io.micronaut.security.rules.SecurityRuleResult
import io.micronaut.web.router.RouteAttributes
import io.micronaut.web.router.UriRouteMatch
import jakarta.inject.Singleton
import org.reactivestreams.Publisher
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import reactor.core.publisher.Mono

@Singleton
class CredentialKindRule implements SecurityRule<HttpRequest<?>> {

    private static final Logger log = LoggerFactory.getLogger(CredentialKindRule)
    static final Set<String> CREDENTIAL_KINDS = ["user", "app", "handoffcode", "forgotpasswordlink"] as Set
    static final Set<String> AUTH_ONLY_KINDS = ["handoffcode"] as Set
    static final Set<String> AUTH_WRITTEN_KINDS = ["user", "app"] as Set
    static final Set<String> PLATFORM_ROLES = [Roles.ADMIN, Roles.SYSTEM, Roles.INTERNAL] as Set
    static final String AUTH_SERVICE_TYPE = "auth"
    static final Map<String, Set<String>> SECRET_PROPERTIES = [user: ["password", "salt"] as Set, app: ["clientsecret", "salt"] as Set]

    @Override
    int getOrder() {
        return -2000
    }

    @Override
    Publisher<SecurityRuleResult> check(HttpRequest<?> request, Authentication authentication) {
        UriRouteMatch route = RouteAttributes.getRouteMatch(request)
                .filter { it instanceof UriRouteMatch }
                .map { it as UriRouteMatch }
                .orElse(null)
        String kind = route?.variableValues?.get("kind") as String
        String role = authentication?.roles?.find()
        String type = authentication?.attributes?.get("type") as String
        if (refuses(kind, role, type, isReadOnly(route))) {
            log.info("Refused ${request.method} ${request.path} for role ${role} and type ${type}: ${kind} holds credentials")
            return Mono.just(SecurityRuleResult.REJECTED)
        }
        return Mono.just(SecurityRuleResult.UNKNOWN)
    }

    static boolean refuses(String kind, String role, String type, boolean readOnly) {
        String normalizedKind = kind?.toLowerCase()
        if (normalizedKind in AUTH_ONLY_KINDS || (normalizedKind in AUTH_WRITTEN_KINDS && !readOnly)) {
            return type != AUTH_SERVICE_TYPE
        }
        return normalizedKind in CREDENTIAL_KINDS && !(role in PLATFORM_ROLES)
    }

    static boolean isReadOnly(UriRouteMatch route) {
        return route?.annotationMetadata?.stringValue(Secure, "permissions")?.orElse(null) == Permissions.READ
    }

    static boolean withholds(String kind, String property, String type) {
        return type != AUTH_SERVICE_TYPE && isSecret(kind, property)
    }

    static void requireQueryable(String kind, String property) {
        if (isSecret(kind, property)) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "${kind} cannot be filtered or sorted by ${property}")
        }
    }

    private static boolean isSecret(String kind, String property) {
        return SECRET_PROPERTIES[kind?.toLowerCase()]?.contains(property?.toLowerCase()) ?: false
    }
}
