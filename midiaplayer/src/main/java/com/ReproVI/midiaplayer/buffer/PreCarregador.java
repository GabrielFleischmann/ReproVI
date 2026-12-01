package com.ReproVI.midiaplayer.buffer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Baixa em segundo plano os próximos segmentos do vídeo e os guarda no SegmentoBuffer,
 * para que, quando o player pedir, o segmento já esteja em memória (HIT).
 *
 * Funcionamento:
 * - O ProxyService chama agendarProximos(url) a cada segmento de mídia pedido.
 * - As URLs dos próximos N segmentos são derivadas do número no fim do nome
 *   (ex.: ..._5.m4v -> ..._6.m4v, ..._7.m4v) e empilhadas na Pilha.
 * - Uma thread consumidora desempilha e baixa cada URL que ainda não está no buffer.
 */
public class PreCarregador implements Runnable {

    // Segmento de mídia DASH: "<qualquer coisa>_<número>.m4v" ou ".m4a"
    private static final Pattern SEGMENTO_NUMERADO = Pattern.compile("^(.*_)(\\d+)(\\.m4[va])$");

    private final Pilha<String> pilha;
    private final SegmentoBuffer segmentoBuffer;
    private final HttpClient httpClient;
    private final Object lock = new Object();

    private boolean ativo;
    private long MaxBytes;
    private volatile boolean Executa;
    private Thread thread;

    /**
     * @param httpClient cliente compartilhado; deve NÃO seguir redirecionamentos, para que o
     *                   pré-carregamento não saia dos hosts permitidos pelo proxy
     * @param MaxBytes   limite total de bytes no buffer para o pré-carregamento (0 = sem limite)
     */
    public PreCarregador(Pilha<String> pilha, SegmentoBuffer segmentoBuffer, HttpClient httpClient,
            boolean ativo, long MaxBytes) {
        if (pilha == null) {
            throw new IllegalArgumentException("A Pilha não pode ser vazia");
        }
        if (segmentoBuffer == null) {
            throw new IllegalArgumentException("SegmentoBuffer não pode ser vazio");
        }
        if (httpClient == null) {
            throw new IllegalArgumentException("HttpClient não pode ser nulo");
        }
        if (MaxBytes < 0) {
            throw new IllegalArgumentException("Tamanho máximo em bytes não pode ser negativo");
        }

        this.pilha = pilha;
        this.segmentoBuffer = segmentoBuffer;
        this.httpClient = httpClient;
        this.ativo = ativo;
        this.MaxBytes = MaxBytes;
        this.Executa = false;
    }

    /** Inicia a thread consumidora. Chamado pelo Spring ao criar o bean. */
    public synchronized void iniciar() {
        if (Executa) {
            return;
        }
        Executa = true;
        thread = new Thread(this, "PreCarregador");
        thread.setDaemon(true);
        thread.start();
    }

    /** Encerra a thread consumidora. Chamado pelo Spring ao desligar a aplicação. */
    public void parar() {
        Executa = false;
        synchronized (lock) {
            lock.notifyAll();
        }
        pilha.limpar();
        if (thread != null) {
            thread.interrupt();
        }
    }

    /** Liga/desliga o pré-carregamento junto com o buffer. Ao desligar, descarta os pendentes. */
    public void setAtivo(boolean ativo) {
        synchronized (lock) {
            this.ativo = ativo;
            if (ativo) {
                lock.notifyAll();
            }
        }
        if (!ativo) {
            pilha.limpar();
        }
    }

    public boolean Ativo() {
        synchronized (lock) {
            return ativo;
        }
    }

    public synchronized void setMaxBytes(long MaxBytes) {
        if (MaxBytes < 0) {
            throw new IllegalArgumentException("Tamanho máximo em bytes não pode ser negativo");
        }
        this.MaxBytes = MaxBytes;
    }

    public synchronized long getMaxBytes() {
        return MaxBytes;
    }

    /**
     * Agenda os próximos {@code quantidade} segmentos depois de {@code atual}.
     *
     * A Pilha é LIFO: empilhamos do mais distante para o mais próximo, assim o próximo
     * segmento (atual + 1) fica no topo e é baixado primeiro. Quando a pilha lota, ela
     * sobrescreve os itens mais antigos, que são os de pedidos já ultrapassados.
     */
    public void agendarProximos(URI atual, int quantidade) {
        if (atual == null || quantidade <= 0 || !Ativo()) {
            return;
        }

        String url = atual.toString();
        Matcher m = SEGMENTO_NUMERADO.matcher(url);
        if (!m.matches()) {
            return; // não é segmento numerado (manifesto, init com query etc.)
        }

        long numero;
        try {
            numero = Long.parseLong(m.group(2));
        } catch (NumberFormatException e) {
            return;
        }

        for (int i = quantidade; i >= 1; i--) {
            String proxima = m.group(1) + (numero + i) + m.group(3);
            if (!segmentoBuffer.contem(proxima)) {
                pilha.empilhar(proxima);
            }
        }
    }

    private byte[] baixarSegmento(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() == 404) {
            return null; // passou do último segmento do vídeo
        }
        if (response.statusCode() != 200) {
            throw new IOException("HTTP " + response.statusCode() + " para " + url);
        }
        return response.body();
    }

    private void aguardarSeInativo() throws InterruptedException {
        synchronized (lock) {
            while (Executa && !ativo) {
                lock.wait();
            }
        }
    }

    /** Laço consumidor: desempilha (bloqueia se vazia), baixa e guarda no buffer. */
    @Override
    public void run() {
        while (Executa && !Thread.currentThread().isInterrupted()) {
            try {
                aguardarSeInativo();
                if (!Executa) {
                    break;
                }

                String url = pilha.desempilhar();
                if (url == null || !Executa) {
                    break;
                }

                // Buffer desligado enquanto esperava: descarta (setAtivo(false) já limpou a pilha)
                if (!Ativo()) {
                    continue;
                }

                // O player pode ter pedido esse segmento antes do pré-carregador chegar nele
                if (segmentoBuffer.contem(url)) {
                    continue;
                }

                byte[] segmento = baixarSegmento(url);
                if (segmento == null || segmento.length == 0) {
                    continue;
                }

                // Respeita o limite total de memória (buffer.tamanho-maximo-mb)
                long limite = getMaxBytes();
                if (limite > 0 && segmentoBuffer.getBytesUsados() + segmento.length > limite) {
                    continue;
                }

                // Confere de novo: o buffer pode ter sido desligado durante o download
                if (Ativo()) {
                    segmentoBuffer.guardar(url, segmento);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.err.println("[PreCarregador] " + e.getMessage());
            }
        }
        Executa = false;
    }
}
