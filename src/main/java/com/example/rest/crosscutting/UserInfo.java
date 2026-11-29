package com.example.rest.crosscutting;

import java.util.List;

/** Thông tin người dùng hiện tại – kết quả của {@link CurrentUserArgumentResolver}. */
public record UserInfo(String userId, List<String> roles) {

    public static final UserInfo ANONYMOUS = new UserInfo("anonymous", List.of());

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
