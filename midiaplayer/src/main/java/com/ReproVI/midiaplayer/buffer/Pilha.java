package com.ReproVI.midiaplayer.buffer;

public class Pilha <T> {

    private Object[] itens;
    private int topo;
    private int tamanho;

    public Pilha(int capacidade){

        if (capacidade <= 0) {
            throw new IllegalArgumentException("Capacidade deve ser positiva");
        }

        this.itens = new Object[capacidade];
        this.topo = 0;
        this.tamanho = 0;
    }

    public synchronized void empilhar(T item) {

        itens[topo] = item;

        // Avança o índice do topo e retorna ao início do vetor ao atingir o limite
        topo = (topo + 1) % itens.length;

        if (tamanho < itens.length) {
            tamanho++;
        }

        notifyAll();
    }

    @SuppressWarnings("unchecked")
    public synchronized T desempilhar() {
        while (tamanho == 0) {
            try {
                wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
        }

        // Retrocede o índice do topo para localizar o último elemento inserido
        topo = (topo - 1 + itens.length) % itens.length;

        T item = (T) itens[topo];
        itens[topo] = null;
        tamanho--;

        return item;
    }

    public synchronized void limpar() {
        for (int i = 0; i < itens.length; i++) {
            itens[i] = null;
        }

        topo = 0;
        tamanho = 0;
        notifyAll();
    }

    public synchronized boolean getVazia() {
        return tamanho == 0;
    }

    public synchronized int getTamanho() {
        return tamanho;
    }
}