const VELOCIDADES = [0.25, 0.5, 0.75, 1, 1.25, 1.5, 2];

const video = document.getElementById("video");
const reprodutor = document.getElementById("reprodutor");
const btnPlay = document.getElementById("btnPlay");
const progresso = document.getElementById("progresso");
const tempo = document.getElementById("tempo");
const btnMudo = document.getElementById("btnMudo");
const volume = document.getElementById("volume");
const btnVelocidade = document.getElementById("btnVelocidade");
const menuVelocidade = document.getElementById("menuVelocidade");
const menuQualidade = document.getElementById("menuQualidade");
const btnBuffer = document.getElementById("btnBuffer");
const btnTela = document.getElementById("btnTela");
const formUrl = document.getElementById("formUrl");
const urlVideo = document.getElementById("urlVideo");
const urlStatus = document.getElementById("urlStatus");

const API_BASE = "http://localhost:8080";
const API_PROXY = `${API_BASE}/api/proxy/`;
const API_BUFFER = `${API_BASE}/api/buffer`;

let arrastando = false;
let timerControles;
let bufferAtivo = false;
let itemVelocidadeNormal;

function viaProxy(url) {
    if (url.startsWith(API_PROXY)) return url;
    const u = new URL(url);
    return `${API_PROXY}${u.protocol.slice(0, -1)}/${u.host}${u.pathname}${u.search}`;
}

const player = dashjs.MediaPlayer().create();
player.extend("RequestModifier", () => ({
    modifyRequestURL: url => viaProxy(url)
}), true);
// Buffer do dash.js: mínimo quando o buffer está OFF, padrão do dash.js quando está ON
const BUFFER_PLAYER_MINIMO = {
    stableBufferTime: 1,
    bufferTimeAtTopQuality: 1,
    bufferTimeAtTopQualityLongForm: 1,
    bufferToKeep: 0
};
const BUFFER_PLAYER_PADRAO = {
    stableBufferTime: 12,
    bufferTimeAtTopQuality: 30,
    bufferTimeAtTopQualityLongForm: 60,
    bufferToKeep: 20
};

function configurarBufferPlayer(ativo) {
    player.updateSettings({ streaming: { buffer: ativo ? BUFFER_PLAYER_PADRAO : BUFFER_PLAYER_MINIMO } });
}

configurarBufferPlayer(false);
player.initialize(video, urlVideo.value, false);

function formatarTempo(segundos) {
    if (!isFinite(segundos)) return "0:00";
    const s = String(Math.floor(segundos % 60)).padStart(2, "0");
    const m = Math.floor((segundos / 60) % 60);
    const h = Math.floor(segundos / 3600);
    return h > 0 ? `${h}:${String(m).padStart(2, "0")}:${s}` : `${m}:${s}`;
}

function mostrarTempo(atual) {
    tempo.textContent = `${formatarTempo(atual)} / ${formatarTempo(video.duration)}`;
}

function preencherBarra(input) {
    const pct = (input.value / (input.max || 1)) * 100;
    input.style.setProperty("--pct", `${pct}%`);
}

function mostrarControles() {
    reprodutor.classList.add("ativo");
    clearTimeout(timerControles);
    timerControles = setTimeout(esconderControles, 2500);
}

function esconderControles() {
    if (!video.paused) reprodutor.classList.remove("ativo");
}

function alternarPlay() {
    if (video.paused) video.play();
    else video.pause();
}

function alternarMudo() {
    video.muted = !video.muted;
    if (!video.muted && video.volume === 0) video.volume = 0.5;
}

function alternarTelaCheia() {
    if (document.fullscreenElement) document.exitFullscreen();
    else reprodutor.requestFullscreen();
}

function fecharMenus() {
    document.querySelectorAll(".menu.aberto").forEach(menu => menu.classList.remove("aberto"));
}

function adicionarItem(menu, texto, aoClicar) {
    const li = document.createElement("li");
    li.textContent = texto;
    li.addEventListener("click", () => {
        aoClicar();
        menu.querySelectorAll("li").forEach(item => item.classList.toggle("ativo", item === li));
        fecharMenus();
    });
    menu.appendChild(li);
    return li;
}

function definirVelocidade(v) {
    video.playbackRate = v;
    btnVelocidade.textContent = `${v}x`;
}

function definirAbrAutomatico(ativo) {
    player.updateSettings({ streaming: { abr: { autoSwitchBitrate: { video: ativo } } } });
}

function montarMenuQualidade() {
    menuQualidade.innerHTML = "";
    adicionarItem(menuQualidade, "Automático", () => definirAbrAutomatico(true)).classList.add("ativo");

    const qualidades = player.getBitrateInfoListFor("video") || [];
    qualidades
        .sort((a, b) => b.height - a.height)
        .forEach(q => {
            adicionarItem(menuQualidade, `${q.height}p (${Math.round(q.bitrate / 1000)} kbps)`, () => {
                definirAbrAutomatico(false);
                player.setQualityFor("video", q.qualityIndex, true);
            });
        });
}

function mostrarStatus(texto, tipo = "") {
    urlStatus.textContent = texto;
    urlStatus.dataset.tipo = tipo;
    urlVideo.setAttribute("aria-invalid", tipo === "erro");
}

function urlValida(texto) {
    try {
        return ["http:", "https:"].includes(new URL(texto).protocol);
    } catch {
        return false;
    }
}

function carregarVideo(url) {
    video.pause();
    menuQualidade.innerHTML = "";
    definirAbrAutomatico(true);
    itemVelocidadeNormal.click();
    progresso.value = 0;
    preencherBarra(progresso);
    tempo.textContent = "0:00 / 0:00";
    mostrarStatus("Carregando vídeo…", "carregando");
    player.attachSource(url);
}

function atualizarBotaoBuffer() {
    btnBuffer.classList.toggle("ligado", bufferAtivo);
    btnBuffer.setAttribute("aria-pressed", bufferAtivo);
    btnBuffer.querySelector(".estado").textContent = bufferAtivo ? "ON" : "OFF";
}

VELOCIDADES.forEach(v => {
    const li = adicionarItem(menuVelocidade, v === 1 ? "Normal" : `${v}x`, () => definirVelocidade(v));
    if (v === 1) {
        li.classList.add("ativo");
        itemVelocidadeNormal = li;
    }
});

document.querySelectorAll(".opcao").forEach(opcao => {
    const menu = opcao.querySelector(".menu");
    opcao.querySelector("button").addEventListener("click", () => {
        const abrir = !menu.classList.contains("aberto");
        fecharMenus();
        menu.classList.toggle("aberto", abrir);
    });
});

document.addEventListener("click", e => {
    if (!e.target.closest(".opcao")) fecharMenus();
});

reprodutor.addEventListener("mousemove", mostrarControles);
reprodutor.addEventListener("mouseleave", esconderControles);

btnPlay.addEventListener("click", alternarPlay);
video.addEventListener("click", alternarPlay);
video.addEventListener("dblclick", alternarTelaCheia);
btnMudo.addEventListener("click", alternarMudo);
btnTela.addEventListener("click", alternarTelaCheia);

video.addEventListener("play", () => {
    reprodutor.classList.add("tocando");
    btnPlay.textContent = "pause";
    btnPlay.setAttribute("aria-label", "Pausar");
    mostrarControles();
});

video.addEventListener("pause", () => {
    reprodutor.classList.remove("tocando");
    btnPlay.textContent = "play_arrow";
    btnPlay.setAttribute("aria-label", "Reproduzir");
});

function atualizarProgresso() {
    if (arrastando) return;
    progresso.max = video.duration || 0;
    progresso.value = video.currentTime;
    preencherBarra(progresso);
    mostrarTempo(video.currentTime);
}

video.addEventListener("loadedmetadata", atualizarProgresso);
video.addEventListener("timeupdate", atualizarProgresso);

progresso.addEventListener("input", () => {
    arrastando = true;
    preencherBarra(progresso);
    mostrarTempo(progresso.value);
});

progresso.addEventListener("change", () => {
    video.currentTime = progresso.value;
    arrastando = false;
});

volume.addEventListener("input", () => {
    video.volume = volume.value;
    video.muted = video.volume === 0;
});

video.addEventListener("volumechange", () => {
    const nivel = video.muted ? 0 : video.volume;
    volume.value = nivel;
    preencherBarra(volume);

    if (nivel === 0) btnMudo.textContent = "volume_off";
    else if (nivel < 0.5) btnMudo.textContent = "volume_down";
    else btnMudo.textContent = "volume_up";
    btnMudo.setAttribute("aria-label", video.muted ? "Ativar som" : "Silenciar");
});

document.addEventListener("fullscreenchange", () => {
    const cheia = Boolean(document.fullscreenElement);
    btnTela.textContent = cheia ? "fullscreen_exit" : "fullscreen";
    btnTela.setAttribute("aria-label", cheia ? "Sair da tela cheia" : "Tela cheia");
});

async function alterarBuffer(ativo) {
    const resposta = await fetch(API_BUFFER, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ ativo })
    });
    if (!resposta.ok) throw new Error(`HTTP ${resposta.status}`);
    const status = await resposta.json();
    bufferAtivo = status.ativo;
    configurarBufferPlayer(bufferAtivo);
    atualizarBotaoBuffer();
    document.dispatchEvent(new CustomEvent("bufferToggle", { detail: { ativo: bufferAtivo, status, player } }));
}

btnBuffer.addEventListener("click", async () => {
    btnBuffer.disabled = true;
    try {
        await alterarBuffer(!bufferAtivo);
    } catch {
        mostrarStatus("Não foi possível alterar o buffer. Confira se o backend está rodando.", "erro");
    } finally {
        btnBuffer.disabled = false;
    }
});

formUrl.addEventListener("submit", e => {
    e.preventDefault();
    const url = urlVideo.value.trim();

    if (urlValida(url)) {
        carregarVideo(url);
    } else {
        mostrarStatus("Digite uma URL completa, começando com http:// ou https://.", "erro");
        urlVideo.focus();
    }
});

player.on(dashjs.MediaPlayer.events.STREAM_INITIALIZED, () => {
    montarMenuQualidade();
    mostrarStatus("");
});

player.on(dashjs.MediaPlayer.events.ERROR, () => {
    mostrarStatus("Não foi possível abrir esse vídeo. Confira se o backend está rodando, se o host está em buffer.hosts-permitidos e se a URL aponta para um manifesto DASH (.mpd).", "erro");
});

document.addEventListener("keydown", e => {
    if (e.target.matches("input")) return;
    mostrarControles();

    if (e.key === "k" || (e.key === " " && !e.target.matches("button"))) {
        e.preventDefault();
        alternarPlay();
    }
    if (e.key === "ArrowRight") video.currentTime += 5;
    if (e.key === "ArrowLeft") video.currentTime -= 5;
    if (e.key === "m") alternarMudo();
    if (e.key === "f") alternarTelaCheia();
});

preencherBarra(volume);
atualizarBotaoBuffer();
// O buffer começa desligado: garante que o backend também esteja OFF ao abrir a página
alterarBuffer(false).catch(() => {});
