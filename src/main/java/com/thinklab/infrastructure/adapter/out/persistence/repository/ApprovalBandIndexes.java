package com.thinklab.infrastructure.adapter.out.persistence.repository;

import com.mongodb.client.model.IndexModel;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.thinklab.kit.data.DeclaredIndexes;
import jakarta.inject.Singleton;
import org.bson.Document;

import java.util.List;

/**
 * The indexes of the collection, which the kit creates at startup (kit ADR-012). At most one active band of a currency starts at an amount,
 * and a retired one frees its lower bound (ADR-036).
 */
@Singleton
public class ApprovalBandIndexes implements DeclaredIndexes {

    @Override
    public String collection() {
        return ApprovalBandMongoRepositoryAdapter.COLLECTION_NAME;
    }

    @Override
    public List<IndexModel> indexes() {
        return List.of(
                new IndexModel(Indexes.ascending("organisationId", "currency", "fromMinor"),
                        new IndexOptions().name("organisationId_1_currency_1_fromMinor_1_active")
                                .unique(true).partialFilterExpression(new Document("status", "ACTIVE"))));
    }
}
