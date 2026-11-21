package com.example.property;

import com.example.property.domain.MaintenanceRequest;
import com.example.property.infraI.InfraiClient;
import com.example.property.service.MaintenanceService;

public final class MaintenanceServiceTest {
    public static void main(String[] args) {
        var fake = new InfraiClient(null) {
            public String userId(String id) { return id; }
            public String flagValue(String key) { return "enabled"; }
        };
        var request = new MaintenanceRequest("req-1", "tenant-7", "property-8", false, false, 10);
        var service = new MaintenanceService(fake);
        var first = service.plan(request); var second = service.plan(request);
        if (!first.variant().equals(second.variant()) || !first.checklist().equals(second.checklist())) throw new AssertionError("bucket changed");
        System.out.println("stable assignment verified: " + first.variant());
    }
}
