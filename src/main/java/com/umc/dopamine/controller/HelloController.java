package com.umc.dopamine.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/")
    public String getHello() {
        return "This is UMC 11th Hackathon";
    }
}
