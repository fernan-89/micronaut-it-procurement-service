package com.thinklab.domain.model;

import com.thinklab.domain.model.PurchaseOrder.Status;

import java.util.Map;

/** How many purchase orders an organisation has in each status it has any in, and how many of the placed ones are late. */
public record PurchaseOrderCounts(Map<Status, Long> byStatus, long late) {

    public long total() {
        return byStatus.values().stream().mapToLong(Long::longValue).sum();
    }
}
