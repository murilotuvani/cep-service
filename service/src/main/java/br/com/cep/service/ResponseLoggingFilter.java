package br.com.cep.service;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Registra no log, em INFO, cada resposta: método, caminho, CEP pesquisado, status, tempo total
 * em milissegundos (da chegada da requisição até a resposta pronta para envio) e corpo.
 */
@Component
public class ResponseLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(ResponseLoggingFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        long start = System.nanoTime();
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        try {
            chain.doFilter(request, wrapper);
        } finally {
            String body = new String(wrapper.getContentAsByteArray(), StandardCharsets.UTF_8);
            wrapper.copyBodyToResponse();
            long millis = (System.nanoTime() - start) / 1_000_000;
            log.info("{} {} cep={} status={} tempo={} ms resposta={}", request.getMethod(),
                    request.getRequestURI(), cep(request), wrapper.getStatus(), millis, body);
        }
    }

    /** O CEP pesquisado é o caminho sem a barra inicial, como foi enviado. */
    private static String cep(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/") ? path.substring(1) : path;
    }
}
