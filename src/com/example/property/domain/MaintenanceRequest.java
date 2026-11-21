package com.example.property.domain;

public record MaintenanceRequest(String requestId, String tenantId, String propertyId, boolean urgent,
                                 boolean documentsReady, int daysUntilInspection) {}
