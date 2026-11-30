package com.ReproVI.midiaplayer.api;
import java.io.IOException;
import java.net.*;
import java.net.http.HttpTimeoutException;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import com.ReproVI.midiaplayer.config.BufferProperties;
import com.ReproVI.midiaplayer.service.ProxyService;
import com.ReproVI.midiaplayer.service.ProxyService.RespostaProxy;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api")
public class ProxyController {

    private static final String PREFIXO_PROXY = "/api/proxy/";

    private final ProxyService proxyService;
    private final List<String> hostsPermitidos;

    public ProxyController(ProxyService proxyService, BufferProperties propriedades) {
        this.proxyService = proxyService;
        this.hostsPermitidos = propriedades.hostsPermitidos().stream()
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .toList();
    }

    @GetMapping("/proxy/**")
    public ResponseEntity<byte[]> proxy(
            HttpServletRequest request,
            @RequestHeader(value = HttpHeaders.RANGE, required = false) String range) {

        URI destino;
        try {
            destino = montarDestino(request);
        } catch (URISyntaxException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }

        if (!hostPermitido(destino)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        try {
            RespostaProxy resposta = proxyService.buscar(destino, range);

            ResponseEntity.BodyBuilder builder = ResponseEntity.status(resposta.status())
                    .header(HttpHeaders.CONTENT_TYPE, resposta.contentType())
                    .header("X-Buffer-Status", resposta.statusBuffer());
            if (resposta.contentRange() != null) {
                builder.header(HttpHeaders.CONTENT_RANGE, resposta.contentRange());
            }
            return builder.body(resposta.corpo());

        } catch (HttpTimeoutException e) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).build();
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).build();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        }
    }

    private static URI montarDestino(HttpServletRequest request) throws URISyntaxException {
        String caminho = request.getRequestURI().substring(request.getContextPath().length());
        if (!caminho.startsWith(PREFIXO_PROXY)) {
            throw new IllegalArgumentException("Caminho fora do proxy");
        }

        String resto = caminho.substring(PREFIXO_PROXY.length());
        int barra = resto.indexOf('/');
        if (barra <= 0) {
            throw new IllegalArgumentException("Esquema ou host ausente");
        }

        String esquema = resto.substring(0, barra).toLowerCase(Locale.ROOT);
        if (!esquema.equals("http") && !esquema.equals("https")) {
            throw new IllegalArgumentException("Esquema não suportado");
        }

        String query = request.getQueryString();
        String url = esquema + "://" + resto.substring(barra + 1) + (query != null ? "?" + query : "");
        return new URI(url);
    }

    private boolean hostPermitido(URI destino) {
        return destino.getHost() != null
                && destino.getUserInfo() == null
                && destino.getPort() == -1
                && hostsPermitidos.contains(destino.getHost().toLowerCase(Locale.ROOT));
    }
}
