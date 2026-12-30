package com.thinklab.infrastructure.adapter.out.integration.workflowapproval;

import com.thinklab.domain.exception.ApprovalUnavailableException;
import com.thinklab.domain.exception.InvalidPurchaseOrderStatusException;
import com.thinklab.domain.port.ApprovalServicePort;
import com.thinklab.kit.client.DependencyFailures;
import com.thinklab.kit.domain.DependencyUnavailableException;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Header;
import io.micronaut.http.annotation.PathVariable;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.Put;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.serde.annotation.Serdeable;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.UUID;

/**
 * Outbound Adapter for the workflow-approval Service Domain (ADR-032). An approval service that is down is the platform's 503; one that refuses is this
 * service's 502, with the HTTP status when there was one. Neither repeats its answer; a 409 on a decision (an approver who is not eligible, a request already decided) is a
 * refusal the caller should read, so it is relayed as this service's own 409 with the reason the approval service gave.
 */
@Singleton
public class WorkflowApprovalServiceAdapter implements ApprovalServicePort {

    private static final Logger log = LoggerFactory.getLogger(WorkflowApprovalServiceAdapter.class);
    private static final String SUBJECT_TYPE = "PurchaseOrder";

    private final WorkflowApprovalApiClient apiClient;

    public WorkflowApprovalServiceAdapter(WorkflowApprovalApiClient apiClient) {
        this.apiClient = apiClient;
    }

    @Override
    public Mono<UUID> initiateApprovalRequest(UUID organisationId, UUID purchaseOrderId, UUID requesterId, UUID policyId, String executor) {
        log.debug("[INTEGRATION] Filing an ApprovalRequest for PurchaseOrder: {}", purchaseOrderId);
        return apiClient.initiate(organisationId.toString(), executor, new InitiateApprovalRequestApiRequest(SUBJECT_TYPE, purchaseOrderId, requesterId, policyId))
                .map(ApprovalRequestApiResponse::id)
                .onErrorMap(WorkflowApprovalServiceAdapter::unavailable);
    }

    @Override
    public Mono<ApprovalOutcome> captureDecision(UUID organisationId, UUID approvalRequestId, DecisionOutcome outcome, String executor) {
        log.debug("[INTEGRATION] Forwarding decision [{}] for ApprovalRequest: {}", outcome, approvalRequestId);
        return apiClient.captureDecision(approvalRequestId, organisationId.toString(), executor, new CaptureDecisionApiRequest(outcome.name(), null))
                .map(response -> ApprovalOutcome.valueOf(response.status()))
                .onErrorMap(WorkflowApprovalServiceAdapter::relayConflict);
    }

    @Override
    public Mono<Boolean> policyExists(UUID organisationId, UUID policyId) {
        log.debug("[INTEGRATION] Checking that ApprovalPolicy {} exists", policyId);
        return apiClient.retrievePolicy(policyId, organisationId.toString())
                .map(policy -> true)
                .onErrorResume(error -> error instanceof HttpClientResponseException http && http.getStatus() == HttpStatus.NOT_FOUND, error -> Mono.just(false))
                .onErrorMap(WorkflowApprovalServiceAdapter::unavailable);
    }

    static Throwable relayConflict(Throwable error) {
        if (error instanceof HttpClientResponseException http && http.getStatus() == HttpStatus.CONFLICT) {
            String reason = http.getResponse().getBody(Map.class).map(body -> body.get("detail")).map(String::valueOf).orElse("The approval service refused the decision.");
            return new InvalidPurchaseOrderStatusException(reason);
        }
        return unavailable(error);
    }

    static Throwable unavailable(Throwable error) {
        String what = error instanceof HttpClientResponseException http ? " (HTTP " + http.getStatus().getCode() + ")" : "";
        log.warn("[INTEGRATION] The approval service could not be used{}: {}", what, error.getClass().getSimpleName());
        var failure = new ApprovalUnavailableException("The approval service could not be reached or refused" + what + ".");
        // The cause is this service's own words: the log prints it, and the approval service's answer must not reach the log.
        return DependencyFailures.isUnavailable(error) ? new DependencyUnavailableException("The approval service", failure) : failure;
    }

    @Serdeable
    @Introspected
    record InitiateApprovalRequestApiRequest(String subjectType, UUID subjectId, UUID requesterId, UUID policyId) {}

    @Serdeable
    @Introspected
    record CaptureDecisionApiRequest(String outcome, @Nullable String comment) {}

    @Serdeable
    @Introspected
    record ApprovalRequestApiResponse(UUID id, String status) {}

    @Serdeable
    @Introspected
    record PolicyApiResponse(UUID id) {}
}

/** Declarative Micronaut HTTP Client for the workflow-approval Service Domain. The 'id' maps to the configuration in application.yml. */
@Client(id = "workflow-approval-service", path = "/workflow-approval/v1")
interface WorkflowApprovalApiClient {

    @Post("/initiate")
    Mono<WorkflowApprovalServiceAdapter.ApprovalRequestApiResponse> initiate(
            @Header("X-Tenant-Id") String tenantId,
            @Header("X-Executor") String executor,
            @Body WorkflowApprovalServiceAdapter.InitiateApprovalRequestApiRequest request
    );

    @Get("/policy/{id}/retrieve")
    Mono<WorkflowApprovalServiceAdapter.PolicyApiResponse> retrievePolicy(@PathVariable UUID id, @Header("X-Tenant-Id") String tenantId);

    @Put("/{id}/decision/capture")
    Mono<WorkflowApprovalServiceAdapter.ApprovalRequestApiResponse> captureDecision(
            @PathVariable UUID id,
            @Header("X-Tenant-Id") String tenantId,
            @Header("X-Executor") String executor,
            @Body WorkflowApprovalServiceAdapter.CaptureDecisionApiRequest request
    );
}
