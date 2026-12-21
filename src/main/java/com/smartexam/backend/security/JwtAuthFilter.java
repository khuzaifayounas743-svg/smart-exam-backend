package com.smartexam.backend.security;
import com.smartexam.backend.entity.User;
import com.smartexam.backend.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository userRepository;
    public JwtAuthFilter(JwtService jwtService, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "OPTIONS".equalsIgnoreCase(request.getMethod())
            || path.equals("/api/users/login")
            || path.equals("/api/users/register")
            || path.equals("/api/health");
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            unauthorized(response);
            return;
        }
        JwtService.Claims claims = jwtService.verify(header.substring(7).trim());
        if (claims == null) {
            unauthorized(response);
            return;
        }
        User user = userRepository.findWithUniversityById(claims.userId()).orElse(null);
        if (user == null || user.getStatus() != User.Status.ACTIVE
                || (user.getTokenVersion() == null ? 0 : user.getTokenVersion()) != claims.tokenVersion()
                || !user.getRole().name().equals(claims.role())) {
            unauthorized(response);
            return;
        }
        if (Boolean.TRUE.equals(user.getMustChangePassword())) {
            String path = request.getRequestURI();
            boolean allowed = path.equals("/api/users/me") || path.equals("/api/users/change-password");
            if (!allowed) {
                response.setStatus(403);
                response.setContentType("application/json");
                response.getWriter().write("{\"message\":\"You must change your temporary password before using the app\",\"mustChangePassword\":true}");
                return;
            }
        }
        request.setAttribute("currentUser", user);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
            user.getId(), null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
        chain.doFilter(request, response);
    }
    private void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(401);
        response.setContentType("application/json");
        response.getWriter().write("{\"message\":\"Unauthorized\"}");
    }
}
