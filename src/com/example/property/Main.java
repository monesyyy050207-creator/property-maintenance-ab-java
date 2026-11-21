package com.example.property;

import com.example.property.config.ServiceConfig;
import com.example.property.domain.MaintenanceRequest;
import com.example.property.infraI.InfraiClient;
import com.example.property.service.MaintenanceService;

public final class Main {
    public static void main(String[] args) {
        String userId = System.getenv("INFRAI_USER_ID");
        if (userId == null || !userId.matches("au_usr_[A-Za-z0-9]{20,}"))
            throw new IllegalStateException("INFRAI_USER_ID must be an existing auth user_id (au_usr_ followed by at least 20 alphanumeric characters)");
        var service = new MaintenanceService(new InfraiClient(ServiceConfig.fromEnvironment()));
        var request = new MaintenanceRequest("req-1042", userId, "property-8", false, false, 10);
        System.out.println(service.plan(request));
    }
}
