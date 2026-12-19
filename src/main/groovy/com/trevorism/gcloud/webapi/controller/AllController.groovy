package com.trevorism.gcloud.webapi.controller

import com.google.cloud.datastore.EntityQuery
import com.google.cloud.datastore.Query
import com.trevorism.gcloud.bean.DatastoreClientCache
import com.trevorism.gcloud.bean.EntitySerializer
import com.trevorism.gcloud.webapi.service.EntityList
import com.trevorism.secure.Permissions
import com.trevorism.secure.Roles
import com.trevorism.secure.Secure
import io.micronaut.http.HttpStatus
import io.micronaut.http.MediaType
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Get
import io.micronaut.http.exceptions.HttpStatusException
import io.micronaut.security.authentication.Authentication
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.inject.Inject

@Controller("/all")
class AllController {

    @Inject
    EntitySerializer entitySerializer
    @Inject
    DatastoreClientCache datastoreClientCache

    @Tag(name = "Get All Operations")
    @Operation(summary = "Get all objects of type {kind} in all namespaces **Secure")
    @Get(value = "{kind}", produces = MediaType.APPLICATION_JSON)
    @Secure(value = Roles.SYSTEM, authorizeAudience = true, permissions = Permissions.READ)
    List<Map<String, Object>> readAll(String kind, Authentication authentication) {
        if (authentication?.attributes?.get("tenant")) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "Reading every namespace is limited to platform callers")
        }
        List<Map<String, Object>> allResults = []
        kind = kind.toLowerCase()
        EntityQuery query = EntityQuery.newEntityQueryBuilder().setKind(kind).build()
        def results = datastoreClientCache.datastoreForNamespace(null).run(query)
        allResults.addAll(new EntityList(entitySerializer, results).toList())

        for(String namespace in getNamespaces()){
            def namespaceResult = datastoreClientCache.datastoreForNamespace(namespace).run(query)
            List<Map<String, Object>> objects = new EntityList(entitySerializer, namespaceResult).toList()
            objects.each{
                it.put("tenantId", namespace)
            }
            allResults.addAll(objects)
        }

        return allResults
    }

    private List getNamespaces() {
        def query = Query.newKeyQueryBuilder().setKind("__namespace__").build()
        def results = datastoreClientCache.datastoreForNamespace(null).run(query)
        def list = []
        while (results.hasNext()) {
            String name = results.next().getName()
            if(name)
                list.add(name)
        }
        return list
    }
}
