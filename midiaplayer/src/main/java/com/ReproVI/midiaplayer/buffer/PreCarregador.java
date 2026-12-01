package com.ReproVI.midiaplayer.buffer;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PreCarregador implements Runnable {
    private static final Pattern SEGMENTO_NUMERADO = Pattern.compile("^(.*_)(\\d+)(\\.m4[va])$");

    private final Pilha<String> pilha;
    private final SegmentoBuffer segmentoBuffer;
    private final HttpClient httpClient;
    private final Object lock = new Object();

    private boolean ativo;
    private long MaxBytes;
    private volatile boolean Executa;
    private Thread thread;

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

    public synchronized void iniciar() {
        if (Executa) {
            return;
        }
        Executa = true;
        thread = new Thread(this, "PreCarregador");
        thread.setDaemon(true);
        thread.start();
    }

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

    public void agendarProximos(URI atual, int quantidade) {
        if (atual == null || quantidade <= 0 || !Ativo()) {
            return;
        }

        String url = atual.toString();
        Matcher m = SEGMENTO_NUMERADO.matcher(url);
        if (!m.matches()) {
            return;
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
            return null;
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

                if (!Ativo()) {
                    continue;
                }

                if (segmentoBuffer.contem(url)) {
                    continue;
                }

                byte[] segmento = baixarSegmento(url);
                if (segmento == null || segmento.length == 0) {
                    continue;
                }

                long limite = getMaxBytes();
                if (limite > 0 && segmentoBuffer.getBytesUsados() + segmento.length > limite) {
                    continue;
                }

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
