// Preenche a tabela de estatísticas com métricas do dash.js.
// Funciona com o buffer ligado ou desligado, para permitir a comparação.
(function () {
    if (typeof player === "undefined" || typeof dashjs === "undefined") return;

    const INTERVALO_MS = 1000;
    const TIPOS = ["video", "audio"];
    const SUFIXO = { video: "Video", audio: "Audio" };
    const VAZIO = "—";

    const campo = id => document.getElementById(id);

    function escrever(id, texto) {
        const el = campo(id);
        if (el && el.textContent !== texto) el.textContent = texto;
    }

    function interpretarFrameRate(valor) {
        if (valor == null) return NaN;
        const [num, den] = String(valor).split("/").map(Number);
        return den ? num / den : num;
    }

    // Representação (qualidade) que está sendo tocada agora para o tipo
    function representacaoAtual(tipo) {
        const streamInfo = player.getActiveStream && player.getActiveStream()?.getStreamInfo();
        if (!streamInfo) return {};

        const dashMetrics = player.getDashMetrics();
        const dashAdapter = player.getDashAdapter();
        const troca = dashMetrics.getCurrentRepresentationSwitch(tipo);
        const adaptacao = dashAdapter.getAdaptationForType(streamInfo.index, tipo, streamInfo);
        if (!adaptacao) return {};

        const representacoes = adaptacao.Representation_asArray || [];
        const rep = troca ? representacoes.find(r => r.id === troca.to) : undefined;
        return { adaptacao, rep };
    }

    // Último segmento de mídia baixado com sucesso
    function ultimoSegmento(tipo) {
        const requisicoes = player.getDashMetrics().getHttpRequests(tipo) || [];
        for (let i = requisicoes.length - 1; i >= 0; i--) {
            const r = requisicoes[i];
            if (r.type === "MediaSegment" && r.responsecode >= 200 && r.responsecode < 300) return r;
        }
        return null;
    }

    function duracaoSegmento(tipo, adaptacao, rep) {
        const req = ultimoSegmento(tipo);
        if (req && Number.isFinite(req._mediaduration)) return req._mediaduration;

        const modelo = rep?.SegmentTemplate || adaptacao?.SegmentTemplate;
        if (modelo && modelo.duration) return modelo.duration / (modelo.timescale || 1);
        return NaN;
    }

    function atualizarTipo(tipo) {
        const s = SUFIXO[tipo];
        const dashMetrics = player.getDashMetrics();

        const nivel = dashMetrics.getCurrentBufferLevel(tipo);
        escrever(`bufferLevel${s}`, `${(Number.isFinite(nivel) ? nivel : 0).toFixed(1)} s`);

        // Vazão real medida no download dos segmentos (sobe quando o segmento vem do buffer do backend)
        const vazao = player.getAverageThroughput(tipo);
        escrever(`bitrate${s}`, `${Number.isFinite(vazao) ? Math.round(vazao) : 0} kbps`);

        const { adaptacao, rep } = representacaoAtual(tipo);

        const mime = rep?.mimeType || adaptacao?.mimeType;
        const codecs = rep?.codecs || adaptacao?.codecs;
        escrever(`codec${s}`, mime ? (codecs ? `${mime}; ${codecs}` : mime) : VAZIO);

        const duracao = duracaoSegmento(tipo, adaptacao, rep);
        escrever(`duracaoSegmento${s}`, Number.isFinite(duracao) ? `${duracao.toFixed(2)} s` : VAZIO);

        if (tipo === "video") {
            const largura = rep?.width || video.videoWidth;
            const altura = rep?.height || video.videoHeight;
            escrever("resolucaoVideo", largura && altura ? `${largura}x${altura}` : VAZIO);

            const fps = interpretarFrameRate(rep?.frameRate || adaptacao?.frameRate);
            escrever("framerateVideo", Number.isFinite(fps) ? `${Math.round(fps * 100) / 100} fps` : VAZIO);

            const qualidade = video.getVideoPlaybackQuality ? video.getVideoPlaybackQuality() : null;
            escrever("framedropVideo", String(qualidade ? qualidade.droppedVideoFrames : 0));
        } else {
            // Áudio não tem quadros: framerate e framedrop não se aplicam
            escrever("framerateAudio", VAZIO);
            escrever("framedropAudio", VAZIO);
        }
    }

    function atualizar() {
        TIPOS.forEach(tipo => {
            try {
                atualizarTipo(tipo);
            } catch {
                // Stream ainda não pronto para esse tipo; tenta de novo no próximo ciclo
            }
        });
    }

    function zerar() {
        TIPOS.forEach(tipo => {
            const s = SUFIXO[tipo];
            escrever(`bufferLevel${s}`, "0.0 s");
            escrever(`bitrate${s}`, "0 kbps");
            escrever(`codec${s}`, VAZIO);
            escrever(`duracaoSegmento${s}`, VAZIO);
        });
        escrever("resolucaoVideo", VAZIO);
        escrever("framerateVideo", VAZIO);
        escrever("framedropVideo", "0");
        escrever("framerateAudio", VAZIO);
        escrever("framedropAudio", VAZIO);
    }

    document.getElementById("formUrl")?.addEventListener("submit", zerar);
    player.on(dashjs.MediaPlayer.events.STREAM_INITIALIZED, atualizar);

    zerar();
    setInterval(atualizar, INTERVALO_MS);
})();
