package com.ReproVI.midiaplayer.buffer;

import java.util.Iterator;
import java.util.LinkedHashMap;

public class SegmentoBuffer {

    private final LinkedHashMap<String, byte[]> segmentos;

    private final int capacidade;
    private long bytesUsados;
    private long acertos;
    private long falhas;

    public SegmentoBuffer(int capacidade) {

        if (capacidade <= 0) {
            throw new IllegalArgumentException("Capacidade deve ser positiva");
        }

        this.segmentos = new LinkedHashMap<>(16, 0.75f, false);
        this.capacidade = capacidade;
        this.bytesUsados = 0;
        this.acertos = 0;
        this.falhas = 0;
    }

    public synchronized byte[] buscar(String url) {

        if (url == null) {
            throw new IllegalArgumentException("URL não pode ser nula");
        }

        byte[] segmento = segmentos.get(url);

        if (segmento != null) {
            acertos++;
        } else {
            falhas++;
        }

        return segmento;
    }

    public synchronized boolean contem(String url) {

        if (url == null) {
            throw new IllegalArgumentException("URL não pode ser nula");
        }

        return segmentos.containsKey(url);
    }

    public synchronized void guardar(String url, byte[] segmento) {

        if (url == null || segmento == null) {
            throw new IllegalArgumentException("URL e segmento não podem ser nulos");
        }

        byte[] segmentoAnterior = segmentos.remove(url);
        if (segmentoAnterior != null) {
            bytesUsados -= segmentoAnterior.length;
        }

        segmentos.put(url, segmento);
        bytesUsados += segmento.length;

        Iterator<byte[]> iterador = segmentos.values().iterator();
        while (segmentos.size() > capacidade) {
            bytesUsados -= iterador.next().length;
            iterador.remove();
        }
    }

    public synchronized void limpar() {
        segmentos.clear();
        bytesUsados = 0;
        acertos = 0;
        falhas = 0;
    }

    public synchronized boolean getVazia() {
        return segmentos.isEmpty();
    }

    public synchronized int getTamanho() {
        return segmentos.size();
    }

    public synchronized int getCapacidade() {
        return capacidade;
    }

    public synchronized long getBytesUsados() {
        return bytesUsados;
    }

    public synchronized long getAcertos() {
        return acertos;
    }

    public synchronized long getFalhas() {
        return falhas;
    }

    public synchronized double getTaxaAcerto() {
        long totalBuscas = acertos + falhas;

        if (totalBuscas == 0) {
            return 0;
        }

        return (double) acertos / totalBuscas;
    }
}
