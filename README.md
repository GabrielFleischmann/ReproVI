<div align="center">

# ReproVI

**Player de mídia com proxy HTTP, pré-carregamento em pilha e telemetria em tempo real.**

![Java](https://img.shields.io/badge/Java-Spring%20Boot-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Frontend](https://img.shields.io/badge/Frontend-HTML%20%7C%20CSS%20%7C%20JS-F7DF1E?style=flat-square&logo=javascript&logoColor=black)
![Build](https://img.shields.io/badge/Build-Maven%20Wrapper-C71A36?style=flat-square&logo=apachemaven&logoColor=white)

</div>

---

## Sobre o Projeto

O **ReproVI** intercepta requisições de mídia por meio de um servidor proxy em **Spring Boot**, divide e pré-carrega os segmentos em memória usando uma estrutura de **pilha** (`Pilha.java`) e entrega o fluxo para uma interface web que monitora o comportamento do buffer e da rede em tempo real.

### Como funciona por dentro

```text
[ Navegador (player.js) ]
         │
         ▼  1. Requisita mídia via HTTP
[ ProxyController ] ──▶ [ ProxyService ]
                              │
                              ▼  2. Solicita segmentos antecipados
                       [ PreCarregador ] ──▶ [ Pilha (SegmentoBuffer) ]
                                                    │
         ┌──────────────────────────────────────────┘
         ▼  3. Expõe métricas do buffer (JSON)
[ BufferController ] ──▶ [ estatisticas.js & grafico.js ]
```

1. **Proxy & Streaming (`ProxyController` / `ProxyService`):** intermedia a comunicação entre o player no navegador e a fonte da mídia.
2. **Buffer em Pilha (`Pilha` / `PreCarregador` / `SegmentoBuffer`):** gerencia os blocos pré-carregados em memória antes que o player precise consumi-los.
3. **Observabilidade (`BufferController` + Frontend):** coleta o estado interno da pilha e renderiza métricas e gráficos ao vivo diretamente na interface.

---

## Estrutura do Repositório

Todo o código-fonte está concentrado no módulo `midiaplayer/`:

```text
ReproVI/
├── README.md
└── midiaplayer/
    ├── pom.xml                                 # Dependências e configuração do Maven
    ├── mvnw / mvnw.cmd                         # Maven Wrapper (Linux/macOS e Windows)
    └── src/
        ├── main/
        │   ├── java/com/ReproVI/midiaplayer/
        │   │   ├── MidiaplayerApplication.java # Classe principal Spring Boot
        │   │   ├── api/
        │   │   │   ├── BufferController.java   # Endpoints de leitura do estado do buffer
        │   │   │   └── ProxyController.java    # Endpoints de streaming via proxy
        │   │   ├── buffer/
        │   │   │   ├── Pilha.java              # Implementação da estrutura de pilha
        │   │   │   ├── PreCarregador.java      # Rotina de pré-carregamento de segmentos
        │   │   │   └── SegmentoBuffer.java     # Representação de cada segmento em memória
        │   │   ├── config/
        │   │   │   ├── BufferConfig.java       # Inicialização e beans do buffer
        │   │   │   └── BufferProperties.java   # Mapeamento do application.properties
        │   │   └── service/
        │   │       └── ProxyService.java       # Lógica de encaminhamento e leitura de bytes
        │   └── resources/
        │       ├── application.properties      # Porta do servidor e parâmetros do buffer
        │       └── static/
        │           ├── index.html              # Página principal do player
        │           ├── css/style.css           # Estilização da interface
        │           └── js/
        │               ├── player.js           # Controles de reprodução
        │               ├── estatisticas.js     # Indicadores numéricos em tempo real
        │               └── grafico.js          # Gráficos de preenchimento e desempenho
        └── test/
            └── java/com/ReproVI/midiaplayer/
                └── MidiaplayerApplicationTests.java
```

---

## Começando

### Pré-requisitos

* **JDK** (conforme definido em `midiaplayer/pom.xml`)
* **Maven** — opcional, pois o projeto já inclui o `mvnw`

### Instalação e Execução

```bash
# 1. Clone o repositório
git clone https://github.com/gabrielfleischmann/reprovi.git

# 2. Acesse a pasta do módulo Spring Boot
cd reprovi/midiaplayer

# 3. Suba a aplicação
./mvnw spring-boot:run      # Linux / macOS
mvnw.cmd spring-boot:run    # Windows
```

Com o servidor rodando, abra no navegador:

```text
http://localhost:8080
```

---

## Configuração

As propriedades da aplicação ficam em `midiaplayer/src/main/resources/application.properties` e são vinculadas automaticamente pela classe `BufferProperties`:

```properties
server.port=8080

# Parâmetros mapeados em BufferProperties.java
# (Preencha com as chaves exatas do seu arquivo, ex.: buffer.capacidade, buffer.tamanho-segmento)
```

---

## Referência Rápida da API

| Controller | Pacote | Papel | Rota Base |
| :--- | :--- | :--- | :--- |
| **`ProxyController`** | `...midiaplayer.api` | Faz o proxy do fluxo de mídia solicitado pelo `player.js`. | *(inserir `@RequestMapping`)* |
| **`BufferController`** | `...midiaplayer.api` | Retorna o status atual da `Pilha` e do `PreCarregador` para os gráficos. | *(inserir `@RequestMapping`)* |
