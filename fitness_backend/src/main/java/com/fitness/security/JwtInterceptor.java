package com.fitness.security;

import com.fitness.common.Result;
import com.fitness.common.ResultCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * JWT 鉴权 + 角色拦截
 * 规则：/api/auth/** 放行；其余接口必须携带有效 token；
 *       /api/admin/** 仅 admin，/api/therapist/** 仅 therapist，/api/patient/** 仅 patient。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 跨域预检请求放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String path = request.getRequestURI();
        String token = request.getHeader("Authorization");

        if (token == null || token.isBlank() || !token.startsWith("Bearer ")) {
            writeError(response, ResultCode.UNAUTHORIZED);
            return false;
        }
        try {
            Claims claims = jwtUtil.parseToken(token.substring(7));
            Long userId = jwtUtil.getUserId(claims);
            String role = jwtUtil.getRole(claims);
            jwtUtil.setCurrent(userId, role);

            // 角色路径拦截（第一层功能权限）
            if (path.startsWith("/api/admin/") && !"admin".equals(role)
                    || path.startsWith("/api/therapist/") && !"therapist".equals(role)
                    || path.startsWith("/api/patient/") && !"patient".equals(role)) {
                writeError(response, ResultCode.FORBIDDEN);
                return false;
            }
            request.setAttribute("userId", userId);
            request.setAttribute("role", role);
            return true;
        } catch (ExpiredJwtException e) {
            writeError(response, ResultCode.UNAUTHORIZED);
            return false;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("无效token: {}", e.getMessage());
            writeError(response, ResultCode.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        jwtUtil.clear();
    }

    private void writeError(HttpServletResponse response, ResultCode rc) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK); // 业务错误用 200 + code 表示
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(rc)));
    }
}
