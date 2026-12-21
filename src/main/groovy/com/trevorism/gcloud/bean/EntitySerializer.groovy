package com.trevorism.gcloud.bean

import com.google.cloud.datastore.Entity
import com.google.cloud.datastore.ValueType
import io.micronaut.http.HttpRequest
import io.micronaut.runtime.http.scope.RequestAware
import io.micronaut.runtime.http.scope.RequestScope
import io.micronaut.security.authentication.Authentication
import jakarta.inject.Inject

@RequestScope
class EntitySerializer implements RequestAware {

    @Inject
    DateFormatProvider dateFormatProvider

    private String callerType

    Map<String, Object> serialize(Entity entity) {
        Map<String, Object> map = [:]
        if (entity.key.id) {
            map.put("id", entity.key.id)
        }

        entity.getNames().findAll { !CredentialKindRule.withholds(entity.key.kind, it, callerType) }.each { name ->
            if (entity.getValue(name).getType() == ValueType.TIMESTAMP)
                map.put(name, dateFormatProvider.dateFormat.format(entity.getValue(name).get().toDate()))
            else
                map.put(name, entity.getValue(name).get())
        }
        return map
    }

    @Override
    void setRequest(HttpRequest<?> request) {
        callerType = request.getAttribute("micronaut.AUTHENTICATION", Authentication)
                .map { it.attributes.get("type") as String }
                .orElse(null)
    }
}
