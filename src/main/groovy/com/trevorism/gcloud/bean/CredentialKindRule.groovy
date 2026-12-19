package com.trevorism.gcloud.bean

import com.trevorism.secure.Roles
import io.micronaut.http.HttpRequest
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
    static final Set<String> PLATFORM_ROLES = [Roles.ADMIN, Roles.SYSTEM, Roles.INTERNAL] as Set

    @Override
    int getOrder() {
        return -2000
    }

    @Override
    Publisher<SecurityRuleResult> check(HttpRequest<?> request, Authentication authentication) {
        String kind = RouteAttributes.getRouteMatch(request)
                .filter { it instanceof UriRouteMatch }
                .map { (it as UriRouteMatch).variableValues.get("kind") as String }
                .orElse(null)
        String role = authentication?.roles?.find()
        if (refuses(kind, role)) {
            log.info("Refused ${request.method} ${request.path} for role ${role}: ${kind} holds credentials")
            return Mono.just(SecurityRuleResult.REJECTED)
        }
        return Mono.just(SecurityRuleResult.UNKNOWN)
    }

    static boolean refuses(String kind, String role) {
        return kind?.toLowerCase() in CREDENTIAL_KINDS && !(role in PLATFORM_ROLES)
    }
}
