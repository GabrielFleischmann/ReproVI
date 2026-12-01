package com.ReproVI.midiaplayer.api;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.ReproVI.midiaplayer.buffer.SegmentoBuffer;
import com.ReproVI.midiaplayer.service.ProxyService;

@RestController
@RequestMapping("/api/buffer")
public class BufferController {

    private final ProxyService proxyService;
    private final SegmentoBuffer segmentoBuffer;

    public BufferController(ProxyService proxyService, SegmentoBuffer segmentoBuffer) {
        this.proxyService = proxyService;
        this.segmentoBuffer = segmentoBuffer;
    }

    @PostMapping
    public BufferStatus alterar(@RequestBody AlterarBufferRequisicao corpo) {
        if (corpo.ativo()) {
            proxyService.ligarBuffer();
        } else {
            proxyService.desligarBuffer();
        }
        return status();
    }

    @GetMapping("/status")
    public BufferStatus status() {
        return new BufferStatus(
                proxyService.bufferEstaAtivo(),
                segmentoBuffer.getTamanho(),
                segmentoBuffer.getCapacidade(),
                segmentoBuffer.getBytesUsados(),
                segmentoBuffer.getAcertos(),
                segmentoBuffer.getFalhas(),
                segmentoBuffer.getTaxaAcerto());
    }

    @DeleteMapping
    public ResponseEntity<Void> limpar() {
        segmentoBuffer.limpar();
        return ResponseEntity.noContent().build();
    }

    public record AlterarBufferRequisicao(boolean ativo) {
    }

    public record BufferStatus(
            boolean ativo,
            int segmentos,
            int capacidade,
            long bytesUsados,
            long acertos,
            long falhas,
            double taxaAcerto) {
    }
}
