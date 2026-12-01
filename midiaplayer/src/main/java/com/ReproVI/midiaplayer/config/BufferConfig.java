package com.ReproVI.midiaplayer.config;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.web.servlet.config.annotation.*;
import com.ReproVI.midiaplayer.buffer.Pilha;
import com.ReproVI.midiaplayer.buffer.PreCarregador;
import com.ReproVI.midiaplayer.buffer.SegmentoBuffer;

@Configuration
@EnableConfigurationProperties(BufferProperties.class)
public class BufferConfig implements WebMvcConfigurer {

    private final BufferProperties propriedades;

    public BufferConfig(BufferProperties propriedades) {
        this.propriedades = propriedades;
    }

    @Bean
    SegmentoBuffer segmentoBuffer() {
        return new SegmentoBuffer(propriedades.capacidadeSegmentos());
    }

    @Bean
    Pilha<String> pilhaPreCarregamento() {
        return new Pilha<>(propriedades.capacidadePilha());
    }

    // Thread de pré-carregamento sobe com a aplicação, mas fica parada até o buffer ser ligado
    @Bean(initMethod = "iniciar", destroyMethod = "parar")
    PreCarregador preCarregador(Pilha<String> pilhaPreCarregamento, SegmentoBuffer segmentoBuffer,
            HttpClient httpClient) {
        long maxBytes = (long) propriedades.tamanhoMaximoMb() * 1024 * 1024;
        return new PreCarregador(pilhaPreCarregamento, segmentoBuffer, httpClient, false, maxBytes);
    }

    @Bean
    HttpClient httpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(propriedades.origensPermitidas().toArray(String[]::new))
                .allowedMethods("GET", "POST", "DELETE", "OPTIONS")
                .allowedHeaders("Range", "Content-Type")
                .exposedHeaders("X-Buffer-Status", "Content-Range");
    }
}
