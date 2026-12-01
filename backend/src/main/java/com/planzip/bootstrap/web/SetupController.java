package com.planzip.bootstrap.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SetupController {

    @GetMapping("/api/setup")
    SetupResponse setup() {
        return new SetupResponse("plan.zip", "ready");
    }

    record SetupResponse(String application, String status) {}
}
