package com.fitness.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fitness.common.Result;
import com.fitness.common.ResultCode;
import com.fitness.entity.Therapist;
import com.fitness.entity.User;
import com.fitness.mapper.TherapistMapper;
import com.fitness.mapper.UserMapper;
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
 * 规则：认证公开接口放行；其余接口必须携带有效 token；
 *       /api/admin/** 仅 admin，/api/therapist/** 仅 therapist，/api/patient/** 仅 patient。
 *       同时校验账号启用状态与康复师审核状态，禁用/未审核账号的旧 token 立即失效。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final ObjectMapper objectMapper;
    private final UserMapper userMapper;
    private final TherapistMapper therapistMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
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
            User user = userMapper.selectById(userId);
            if (user == null) {
                writeError(response, ResultCode.UNAUTHORIZED);
                return false;
            }
            if (user.getEnabled() == null || user.getEnabled() != 1) {
                // 账号被禁用后旧 token 视为登录失效，前端会自动清理登录态并跳转登录页
                writeError(response, ResultCode.UNAUTHORIZED);
                return false;
            }
            String role = user.getRole();
            if ("therapist".equals(role)) {
                Therapist therapist = therapistMapper.selectOne(new LambdaQueryWrapper<Therapist>()
                        .eq(Therapist::getUserId, userId));
                if (therapist == null || !"approved".equals(therapist.getAuditStatus())) {
                    writeError(response, ResultCode.AUDIT_NOT_PASSED);
                    return false;
                }
            }
            jwtUtil.setCurrent(userId, role);

            // 首次登录强制改密：仅允许访问当前用户信息与修改密码接口
            if (Integer.valueOf(1).equals(user.getFirstLogin())
                    && !"/api/auth/change-password".equals(path)
                    && !"/api/auth/me".equals(path)) {
                writeError(response, ResultCode.NEED_CHANGE_PASSWORD);
                return false;
            }

            // 角色路径拦截（第一层功能权限）
            if ((path.startsWith("/api/admin/") && !"admin".equals(role))
                    || (path.startsWith("/api/therapist/") && !"therapist".equals(role))
                    || (path.startsWith("/api/patient/") && !"patient".equals(role))) {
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
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(rc)));
    }
}
