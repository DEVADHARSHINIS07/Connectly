
package com.connectly.connectly.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "Connectly Backend is Running Successfully!";
    }

    @GetMapping("/api/health")
    public String health() {
        return "Connectly API is Healthy!";
    }
}
