package com.thinklab.application.dto.response;

import io.micronaut.serde.annotation.Serdeable;

import java.util.Map;

/** How many purchase orders the tenant has: all of them, by status (a status with none is left out), and how many are late now. */
@Serdeable
public record PurchaseOrderSummaryResponse(long total, Map<String, Long> byStatus, long late) {}
