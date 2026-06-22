package com.example.novel.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 强制所有 JSON 响应使用 UTF-8 编码，避免中文在客户端出现乱码。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class JsonCharsetFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (response instanceof HttpServletResponse res) {
            String ct = res.getContentType();
            if (ct == null || (ct.startsWith("application/json") && !ct.toLowerCase().contains("charset"))) {
                res.setContentType("application/json; charset=UTF-8");
            }
        }
        chain.doFilter(request, response);
    }
}
