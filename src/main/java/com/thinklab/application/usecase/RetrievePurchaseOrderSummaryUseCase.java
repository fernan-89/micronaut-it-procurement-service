package com.thinklab.application.usecase;

import com.thinklab.application.dto.response.PurchaseOrderSummaryResponse;
import com.thinklab.domain.repository.PurchaseOrderRepository;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.time.Clock;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Use Case for how many purchase orders the tenant has (BIAN Behavior Qualifier: {@code summary/retrieve}): by status, and how many are late now. The store counts,
 * so every order is counted, not only the ones a list would answer (ADR-031).
 */
@Singleton
public class RetrievePurchaseOrderSummaryUseCase {

    private static final Logger log = LoggerFactory.getLogger(RetrievePurchaseOrderSummaryUseCase.class);

    private final PurchaseOrderRepository repository;
    private final Clock clock;

    public RetrievePurchaseOrderSummaryUseCase(PurchaseOrderRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public Mono<PurchaseOrderSummaryResponse> execute(UUID organisationId, String role) {
        log.info("[USE CASE] Counting the PurchaseOrders of organisation: {}", organisationId);
        return Mono.fromRunnable(() -> ProcurementAccess.requireStaff(role, "count purchase orders"))
                .then(Mono.defer(() -> repository.count(organisationId, InitiatePurchaseOrderUseCase.today(clock))))
                .map(counts -> {
                    Map<String, Long> byStatus = new TreeMap<>();
                    counts.byStatus().forEach((status, orders) -> byStatus.put(status.name(), orders));
                    return new PurchaseOrderSummaryResponse(counts.total(), byStatus, counts.late());
                });
    }
}
