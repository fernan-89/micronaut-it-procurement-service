package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;

import java.util.List;

/**
 * The indexes of the collection, which the kit creates at startup (kit ADR-012). The unique one is what refuses a repeated reference when
 * two requests arrive together, and the other serves the list, newest first.
 */
@Singleton
public class PurchaseOrderIndexes implements DeclaredIndexes {

    @Override
    public String collection() {
        return PurchaseOrderMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId", "reference"), new IndexOptions().name("organisationId_1_reference_1").unique(true)),
                new IndexModel(Indexes.compoundIndex(Indexes.ascending("organisationId", "status"), Indexes.descending("createdAt")),
                        new IndexOptions().name("organisationId_1_status_1_createdAt_-1")));
    }
}
