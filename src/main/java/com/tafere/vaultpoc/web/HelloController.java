package com.tafere.vaultpoc.web;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hello World endpoint. Hits Oracle on every request, which proves the
 * connection pool is healthy even after Vault rotates the password.
 */
@RestController
public class HelloController {

    private final JdbcTemplate jdbcTemplate;

    public HelloController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/hello")
    public Map<String, Object> hello() {
        String dbTime = jdbcTemplate.queryForObject(
                "SELECT TO_CHAR(SYSTIMESTAMP, 'YYYY-MM-DD HH24:MI:SS') FROM dual", String.class);
        String dbUser = jdbcTemplate.queryForObject("SELECT USER FROM dual", String.class);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "Hello World from Spring Boot + Oracle + Vault!");
        body.put("oracleTime", dbTime);
        body.put("connectedAsDbUser", dbUser);
        return body;
    }
}
