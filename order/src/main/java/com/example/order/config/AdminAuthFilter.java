package com.example.order.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 对 /api/admin/* 的请求做 token 校验，/api/admin/login 除外。
 */
@Component
@Order(1)
public class AdminAuthFilter extends OncePerRequestFilter {

    private final AdminAuthService adminAuthService;

    public AdminAuthFilter(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        // 只过滤 /api/admin/ 且排除 /api/admin/login
        if (!path.startsWith("/api/admin/")) {
            return true;
        }
        if ("/api/admin/login".equals(path) && "POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = request.getHeader("X-Admin-Token");
        if (token == null || token.isBlank()) {
            token = request.getParameter("token");
        }
        if (!adminAuthService.validateToken(token)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"请先登录管理端\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }
}
