package com.gestionnaire.gestion.dto;

public record LoginResponse(String token, UserInfo user) {
    public record UserInfo(Long id, String nom, String role) {}
}