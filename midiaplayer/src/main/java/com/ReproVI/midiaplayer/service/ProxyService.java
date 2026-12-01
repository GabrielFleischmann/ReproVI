package com.ReproVI.midiaplayer.service;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.stereotype.Service;
import com.ReproVI.midiaplayer.buffer.PreCarregador;
import com.ReproVI.midiaplayer.buffer.SegmentoBuffer;
import com.ReproVI.midiaplayer.config.BufferProperties;

@Service
public class ProxyService {

    private static final Duration TIMEOUT_REQUISICAO = Duration.ofSeconds(15);

    private final HttpClient httpClient;
    private final SegmentoBuffer buffer;
    private final PreCarregador preCarregador;
    private final int segmentosAFrente;

    // O buffer começa desligado; só é ligado por requisição do usuário (POST /api/buffer)
    private volatile boolean bufferAtivo = false;

    public ProxyService(HttpClient httpClient, SegmentoBuffer buffer, PreCarregador preCarregador,
            BufferProperties propriedades) {
        this.httpClient = httpClient;
        this.buffer = buffer;
        this.preCarregador = preCarregador;
        this.segmentosAFrente = propriedades.segmentosAFrente();
    }

    public void ligarBuffer() {
        bufferAtivo = true;
        preCarregador.setAtivo(true);
    }

    public void desligarBuffer() {
        bufferAtivo = false;
        // Para o pré-carregamento antes de limpar, para não repor segmentos no buffer
        preCarregador.setAtivo(false);
        // Limpa para que "OFF" seja de fato sem buffer
        buffer.limpar();
    }

    public boolean bufferEstaAtivo() {
        return bufferAtivo;
    }

    public RespostaProxy buscar(URI destino, String range)
            throws IOException, InterruptedException {

        boolean cacheavel = bufferAtivo && range == null && !ehManifesto(destino);
        String chave = destino.toString();

        if (cacheavel) {
            // Agenda os próximos segmentos em segundo plano (HIT ou MISS)
            preCarregador.agendarProximos(destino, segmentosAFrente);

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
        // Confere de novo: o buffer pode ter sido desligado durante o download
        if (cacheavel && bufferAtivo && resposta.statusCode() == 200) {
            buffer.guardar(chave, resposta.body());
            statusBuffer = "MISS";
        }

        return new RespostaProxy(resposta.statusCode(), resposta.body(), tipo, contentRange, statusBuffer);
    }

    private static boolean ehManifesto(URI destino) {
        return destino.getPath() != null && destino.getPath().endsWith(".mpd");
    }

    private static String tipoPorExtensao(URI destino) {
        String caminho = destino.getPath() == null ? "" : destino.getPath();
        if (caminho.endsWith(".mpd")) return "application/dash+xml";
        if (caminho.endsWith(".m4v")) return "video/mp4";
        if (caminho.endsWith(".m4a")) return "audio/mp4";
        return "application/octet-stream";
    }

    public record RespostaProxy(int status, byte[] corpo, String contentType, String contentRange, String statusBuffer) {
    }
}
