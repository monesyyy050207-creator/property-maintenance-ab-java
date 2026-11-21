package com.example.property.service;

import com.example.property.domain.*;
import com.example.property.infraI.InfraiClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class MaintenanceService {
    private final InfraiClient client;
    public MaintenanceService(InfraiClient client) { this.client = client; }
    public MaintenancePlan plan(MaintenanceRequest request) {
        String resolved = client.userId(request.tenantId());
        client.flagValue("maintenance-ab");
        boolean treatment = bucket(resolved + ":" + request.requestId());
        boolean reminder = treatment || request.daysUntilInspection() <= 7;
        boolean docs = treatment && !request.documentsReady();
        String checklist = docs ? "collect tenant documents; schedule inspection" : "schedule technician; close request";
        return new MaintenancePlan(request.requestId(), resolved, treatment ? "treatment" : "control", reminder, docs, checklist);
    }
    private static boolean bucket(String value) {
        try { byte[] h = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)); return (h[0] & 0xff) < 128; }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
