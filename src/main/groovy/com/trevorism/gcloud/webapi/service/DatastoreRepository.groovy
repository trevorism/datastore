package com.trevorism.gcloud.webapi.service

import com.google.cloud.datastore.Datastore
import groovy.transform.TypeChecked

/**
 * @author tbrooks
 */
@TypeChecked
interface DatastoreRepository {

    Map<String, Object> create(String kind, Map<String, Object> data)

    Map<String, Object> read(String kind, long id)
    List<Map<String, Object>> readAll(String kind)

    Map<String, Object> update(String kind, long id, Map<String, Object>  data)

    Map<String, Object> delete(String kind, long id)

}
