package com.apisentinel.api_sentinel.Controller;

import com.apisentinel.api_sentinel.dto.APIRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApiController {
    @GetMapping("/hello")
    public String hello()
    {
        return "Welcome to Api Sentinel";
    }

    @GetMapping("/status")
    public String status()
    {
        return "API is running";
    }

    @PostMapping("/apis")
    public String RegisterApi(@RequestBody APIRequest request)
    {
        return "API Name : " + request.getName() + " , URL : " + request.getUrl();
    }
}
