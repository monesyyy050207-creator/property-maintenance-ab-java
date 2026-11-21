package com.example.property.domain;

public record MaintenancePlan(String requestId, String tenantId, String variant, boolean inspectionReminder,
                              boolean documentReview, String checklist) {}
