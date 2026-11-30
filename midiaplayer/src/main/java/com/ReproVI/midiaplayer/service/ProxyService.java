package com.ReproVI.midiaplayer.service;
import java.io.IOException;
import java.net.*;
import java.time.Duration;
import org.springframework.stereotype.Service;
import com.ReproVI.midiaplayer.buffer.PreCarregador;
import com.ReproVI.midiaplayer.buffer.SegmentoBuffer;

@Service
public class ProxyService {

    private static final Duration TIMEOUT_REQUISICAO = Duration.ofSeconds(15);

    private final HttpClient httpClient;
    private final SegmentoBuffer buffer;
    private final PreCarregador preCarregador;

    public ProxyService(HttpClient httpClient, SegmentoBuffer buffer, PreCarregador preCarregador) {
        this.httpClient = httpClient;
        this.buffer = buffer;
        this.preCarregador = preCarregador;
    }

    public RespostaProxy buscar(URI destino, String range, boolean usarBuffer)
            throws IOException, InterruptedException {

        boolean cacheavel = usarBuffer && range == null && !ehManifesto(destino);
        String chave = destino.toString();

        if (cacheavel) {
            byte[] emCache = buffer.buscar(chave);
            if (emCache != null) {
                return new RespostaProxy(200, emCache, tipoPorExtensao(destino), null, "HIT");
            }
        }

        HttpRequest.Builder requisicao = HttpRequest.newBuilder(destino)
                .timeout(TIMEOUT_REQUISICAO)
                .GET();
        if (range != null) {
            requisicao.header("Range", range);
        }

        HttpResponse<byte[]> resposta = httpClient.send(requisicao.build(), HttpResponse.BodyHandlers.ofByteArray());

        String tipo = resposta.headers().firstValue("Content-Type").orElse(tipoPorExtensao(destino));
        String contentRange = resposta.headers().firstValue("Content-Range").orElse(null);

        String statusBuffer = "BYPASS";
        if (cacheavel && resposta.statusCode() == 200) {
            buffer.guardar(chave, resposta.body());
            statusBuffer = "MISS";
        }

        if (usarBuffer) {
            preCarregador.agendarProximos(destino);
        }

        return new RespostaProxy(resposta.statusCode(), resposta.body(), tipo, contentRange, statusBuffer);
    }

    private static boolean ehManifesto(URI destino) {
        return destino.getPath() != null && destino.getPath().endsWith(".mpd");
    }

    private static String tipoPorExtensao(URI destino) {
        return ehManifesto(destino) ? "application/dash+xml" : "application/octet-stream";
    }

    public record RespostaProxy(int status, byte[] corpo, String contentType, String contentRange, String statusBuffer) {
    }
}
