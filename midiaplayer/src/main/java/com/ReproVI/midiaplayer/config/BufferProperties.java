package com.ReproVI.midiaplayer.config;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "buffer")
public record BufferProperties(
        List<String> hostsPermitidos,
        List<String> origensPermitidas,
        int capacidadeSegmentos,
        int segmentosAFrente,
        int capacidadePilha,
        int tamanhoMaximoMb) {

    public BufferProperties {
        hostsPermitidos = hostsPermitidos == null ? List.of() : List.copyOf(hostsPermitidos);
        origensPermitidas = origensPermitidas == null ? List.of() : List.copyOf(origensPermitidas);
    }
}
