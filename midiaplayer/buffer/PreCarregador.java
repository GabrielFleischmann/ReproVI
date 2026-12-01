import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public class PreCarregador implements Runnable {

    private final Pilha<String> pilha;
    private final SegmentoBuffer segmentoBuffer;
    private final HttpClient httpClient;
    private final Object lock = new Object();

    private boolean ativo;
    private long MaxBytes;
    private volatile boolean Executa;
    private Thread thread;

    public PreCarregador(Pilha<String> pilha, SegmentoBuffer segmentoBuffer, boolean ativo, long MaxBytes) {
        if (pilha == null) {
            throw new IllegalArgumentException("A Pilha não pode ser vazia");
        }
        if (segmentoBuffer == null) {
            throw new IllegalArgumentException("SegmentoBuffer não pode ser vazio");
        }
        if (MaxBytes < 0) {
            throw new IllegalArgumentException("Tamanho máximo em bytes não pode ser negativo");
        }

        this.pilha = pilha;
        this.segmentoBuffer = segmentoBuffer;
        this.ativo = ativo;
        this.MaxBytes = MaxBytes;
        this.Executa = false;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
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

    private byte[] baixarSegmento(String url) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();

        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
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

                aguardarSeInativo();
                if (!Executa || !Ativo()) {
                    pilha.empilhar(url);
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
                if (limite > 0 && segmento.length > limite) {
                    continue;
                }

                segmentoBuffer.guardar(url, segmento);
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