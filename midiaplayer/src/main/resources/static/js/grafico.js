(function () {
    const canvas = document.getElementById("canvasMetricas");
    const videoEl = document.getElementById("video");
    const progressoEl = document.getElementById("progresso");
    const formUrlEl = document.getElementById("formUrl");
    const btnLimpar = document.getElementById("btnLimparGrafico");
    const btnToggle = document.getElementById("btnToggleGrafico");

    if (!canvas || !videoEl || typeof player === "undefined") {
        return;
    }

    const ctx = canvas.getContext("2d");
    const MAX_PONTOS = 25;
    const BUFFER_MAX_PADRAO = 15;
    const BITRATE_MAX_PADRAO = 5000;

    let habilitado = true;
    let ultimoSegundo = -1;
    let bitrateKbps = 0;
    let amostras = [];

    function formatarTempoCurto(segundos) {
        if (!isFinite(segundos) || segundos < 0) return "00:00";
        const total = Math.floor(segundos);
        const min = String(Math.floor(total / 60) % 60).padStart(2, "0");
        const seg = String(total % 60).padStart(2, "0");
        return `${min}:${seg}`;
    }

    function obterBitrateAtualKbps() {
        const lista = player.getBitrateInfoListFor("video");
        const indice = player.getQualityFor("video");
        if (lista && lista[indice]) {
            const br = lista[indice].bitrate;
            return br > 50000 ? Math.round(br / 1000) : Math.round(br);
        }
        return bitrateKbps;
    }

    function obterBufferAtualSeg() {
        const buf = player.getBufferLength("video");
        return Number.isFinite(buf) ? Number(buf.toFixed(2)) : 0;
    }

    function registrarAmostra(tempoSegundos) {
        if (!habilitado) return;

        bitrateKbps = obterBitrateAtualKbps();
        const bufferSeg = obterBufferAtualSeg();

        amostras.push({
            tempo: formatarTempoCurto(tempoSegundos),
            buffer: bufferSeg,
            bitrate: bitrateKbps
        });

        if (amostras.length > MAX_PONTOS) {
            amostras.shift();
        }

        desenhar();
    }

    function limparGrafico() {
        ultimoSegundo = -1;
        amostras = [];
        desenhar();
    }

    function ajustarResolucaoCanvas() {
        const rect = canvas.getBoundingClientRect();
        const dpr = window.devicePixelRatio || 1;
        const largura = Math.max(300, Math.floor(rect.width));
        const altura = Math.max(220, Math.floor(rect.height));

        if (canvas.width !== largura * dpr || canvas.height !== altura * dpr) {
            canvas.width = largura * dpr;
            canvas.height = altura * dpr;
        }
        ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
        return { largura, altura };
    }

    function desenharSerie(pontos, maxValor, cor, areaPlot) {
        if (pontos.length === 0) return;

        const { x, y, w, h } = areaPlot;
        const divisor = pontos.length > 1 ? pontos.length - 1 : 1;

        ctx.save();
        ctx.strokeStyle = cor;
        ctx.lineWidth = 2;
        ctx.beginPath();

        pontos.forEach((val, idx) => {
            const px = pontos.length === 1 ? x + w / 2 : x + (idx / divisor) * w;
            const proporcao = Math.min(1, Math.max(0, val / maxValor));
            const py = y + h - proporcao * h;
            if (idx === 0) ctx.moveTo(px, py);
            else ctx.lineTo(px, py);
        });

        ctx.stroke();

        ctx.fillStyle = cor;
        pontos.forEach((val, idx) => {
            const px = pontos.length === 1 ? x + w / 2 : x + (idx / divisor) * w;
            const proporcao = Math.min(1, Math.max(0, val / maxValor));
            const py = y + h - proporcao * h;
            ctx.beginPath();
            ctx.arc(px, py, 3, 0, Math.PI * 2);
            ctx.fill();
        });

        ctx.restore();
    }

    function desenhar() {
        const { largura, altura } = ajustarResolucaoCanvas();
        ctx.clearRect(0, 0, largura, altura);

        const maxBuffer = Math.max(
            BUFFER_MAX_PADRAO,
            ...amostras.map(a => a.buffer)
        );
        const maxBitrate = Math.max(
            BITRATE_MAX_PADRAO,
            ...amostras.map(a => a.bitrate)
        );

        const legendaY = 18;
        ctx.font = "500 12px 'IBM Plex Sans', sans-serif";
        ctx.textBaseline = "middle";

        const leg1X = largura / 2 - 115;
        ctx.fillStyle = "#2f6bff";
        ctx.fillRect(leg1X, legendaY - 6, 12, 12);
        ctx.fillStyle = "#f5f5f5";
        ctx.textAlign = "left";
        ctx.fillText("vídeo buffer", leg1X + 18, legendaY);

        const leg2X = largura / 2 + 20;
        ctx.fillStyle = "#ff6b6b";
        ctx.fillRect(leg2X, legendaY - 6, 12, 12);
        ctx.fillStyle = "#f5f5f5";
        ctx.textAlign = "left";
        ctx.fillText("vídeo bitrate", leg2X + 18, legendaY);

        const padLeft = 64;
        const padRight = 68;
        const padTop = 42;
        const padBottom = 46;

        const plot = {
            x: padLeft,
            y: padTop,
            w: Math.max(60, largura - padLeft - padRight),
            h: Math.max(60, altura - padTop - padBottom)
        };

        const passos = 5;
        ctx.font = "11px 'IBM Plex Sans', sans-serif";
        for (let i = 0; i <= passos; i++) {
            const frac = i / passos;
            const gy = plot.y + plot.h - frac * plot.h;

            ctx.strokeStyle = "rgba(255, 255, 255, 0.08)";
            ctx.lineWidth = 1;
            ctx.beginPath();
            ctx.moveTo(plot.x, gy);
            ctx.lineTo(plot.x + plot.w, gy);
            ctx.stroke();

            const valBuf = (maxBuffer * frac).toFixed(1).replace(".", ",");
            ctx.fillStyle = "#a3a3a3";
            ctx.textAlign = "right";
            ctx.fillText(valBuf, plot.x - 8, gy);

            const valBit = Math.round(maxBitrate * frac);
            ctx.fillStyle = "#a3a3a3";
            ctx.textAlign = "left";
            ctx.fillText(String(valBit), plot.x + plot.w + 8, gy);
        }

        ctx.save();
        ctx.fillStyle = "#7fb0ff";
        ctx.font = "500 12px 'IBM Plex Sans', sans-serif";
        ctx.textAlign = "center";
        ctx.translate(16, plot.y + plot.h / 2);
        ctx.rotate(-Math.PI / 2);
        ctx.fillText("Segundos", 0, 0);
        ctx.restore();

        ctx.save();
        ctx.fillStyle = "#ff6b6b";
        ctx.font = "500 12px 'IBM Plex Sans', sans-serif";
        ctx.textAlign = "center";
        ctx.translate(largura - 14, plot.y + plot.h / 2);
        ctx.rotate(Math.PI / 2);
        ctx.fillText("kbps", 0, 0);
        ctx.restore();

        if (amostras.length > 0) {
            const qtdRotulos = Math.min(6, amostras.length);
            ctx.fillStyle = "#a3a3a3";
            ctx.font = "11px 'IBM Plex Sans', sans-serif";
            ctx.textAlign = "center";

            for (let i = 0; i < qtdRotulos; i++) {
                const idx = qtdRotulos === 1
                    ? 0
                    : Math.round((i / (qtdRotulos - 1)) * (amostras.length - 1));
                const px = amostras.length === 1
                    ? plot.x + plot.w / 2
                    : plot.x + (idx / (amostras.length - 1)) * plot.w;

                ctx.fillText(amostras[idx].tempo, px, plot.y + plot.h + 15);
            }
        }

        ctx.fillStyle = "#a3a3a3";
        ctx.font = "500 12px 'IBM Plex Sans', sans-serif";
        ctx.textAlign = "center";
        ctx.fillText("Tempo", plot.x + plot.w / 2, altura - 10);

        desenharSerie(amostras.map(a => a.buffer), maxBuffer, "#2f6bff", plot);
        desenharSerie(amostras.map(a => a.bitrate), maxBitrate, "#ff6b6b", plot);
    }

    videoEl.addEventListener("timeupdate", () => {
        if (!habilitado) return;
        const segAtual = Math.floor(videoEl.currentTime);
        if (segAtual >= 0 && segAtual !== ultimoSegundo) {
            ultimoSegundo = segAtual;
            registrarAmostra(segAtual);
        }
    });

    if (progressoEl) {
        progressoEl.addEventListener("change", () => {
            limparGrafico();
            registrarAmostra(videoEl.currentTime);
        });
    }

    if (formUrlEl) {
        formUrlEl.addEventListener("submit", () => {
            limparGrafico();
        });
    }

    if (btnLimpar) {
        btnLimpar.addEventListener("click", limparGrafico);
    }

    if (btnToggle) {
        btnToggle.addEventListener("click", () => {
            habilitado = !habilitado;
            btnToggle.classList.toggle("ativo", habilitado);
            btnToggle.setAttribute("aria-pressed", String(habilitado));
            btnToggle.textContent = habilitado ? "Ativo" : "Pausado";
        });
    }

    if (typeof dashjs !== "undefined") {
        player.on(dashjs.MediaPlayer.events.STREAM_INITIALIZED, () => {
            bitrateKbps = obterBitrateAtualKbps();
            registrarAmostra(videoEl.currentTime || 0);
        });

        player.on(dashjs.MediaPlayer.events.QUALITY_CHANGE_RENDERED, (e) => {
            if (e.mediaType === "video") {
                bitrateKbps = obterBitrateAtualKbps();
            }
        });
    }

    window.addEventListener("resize", desenhar);
    desenhar();
})();