package br.com.aps.meteorologia.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Testa o cliente contra um servidor HTTP local que imita a Open-Meteo (sem acessar a internet). */
class ClienteOpenMeteoTest {

    /** Resposta real obtida da Open-Meteo em 20/10/2026. */
    static final String JSON_REAL = """
            {"latitude":-23.514938,"longitude":-46.610504,"generationtime_ms":0.14,"utc_offset_seconds":-10800,
             "timezone":"America/Sao_Paulo","timezone_abbreviation":"GMT-3","elevation":737.0,
             "current_units":{"time":"iso8601","interval":"seconds","temperature_2m":"°C","relative_humidity_2m":"%",
                              "precipitation":"mm","rain":"mm","wind_speed_10m":"km/h","weather_code":"wmo code"},
             "current":{"time":"2026-10-20T22:15","interval":900,"temperature_2m":14.0,"relative_humidity_2m":89,
                        "precipitation":0.00,"rain":0.00,"wind_speed_10m":9.8,"weather_code":3,
                        "apparent_temperature":13.1,"surface_pressure":1015.2,"wind_direction_10m":180,
                        "wind_gusts_10m":14.0,"cloud_cover":45}}
            """;

    static final String JSON_SERIE = """
            {"timezone":"America/Sao_Paulo","hourly":{"time":["2026-10-20T00:00","2026-10-20T01:00"],
            "temperature_2m":[20.0,21.0],"relative_humidity_2m":[80,76],"precipitation":[0.0,0.4],
            "rain":[0.0,0.4],"precipitation_probability":[20,70],"wind_speed_10m":[5.0,7.0],"weather_code":[3,61]}}
            """;

    private HttpServer servidor;

    private ClienteOpenMeteo criarClienteComResposta(int status, String corpo) throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/forecast", troca -> {
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(status, bytes.length);
            try (OutputStream saida = troca.getResponseBody()) {
                saida.write(bytes);
            }
        });
        servidor.start();
        String url = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v1/forecast";
        return new ClienteOpenMeteo(new ObjectMapper(), url, -23.5505, -46.6333, "America/Sao_Paulo", 5);
    }

    @AfterEach
    void pararServidor() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void converteRespostaReal() throws IOException {
        DadosMeteorologicosAtuais dados = criarClienteComResposta(200, JSON_REAL).obterDadosAtuais();

        assertThat(dados.dataHoraFonte()).isEqualTo("2026-10-20T22:15");
        assertThat(dados.temperatura()).isEqualTo(14.0);
        assertThat(dados.umidadeRelativa()).isEqualTo(89);
        assertThat(dados.precipitacao()).isEqualTo(0.0);
        assertThat(dados.chuva()).isEqualTo(0.0);
        assertThat(dados.velocidadeVento()).isEqualTo(9.8);
        assertThat(dados.codigoClima()).isEqualTo(3);
        assertThat(dados.sensacaoTermica()).isEqualTo(13.1);
        assertThat(dados.pressaoSuperficie()).isEqualTo(1015.2);
        assertThat(dados.direcaoVento()).isEqualTo(180);
        assertThat(dados.rajadaVento()).isEqualTo(14.0);
        assertThat(dados.coberturaNuvens()).isEqualTo(45);
    }

    @Test
    void montaUrlComTodasAsVariaveis() throws IOException {
        String uri = criarClienteComResposta(200, JSON_REAL).obterEnderecoConsulta().toString();

        assertThat(uri).contains("latitude=-23.5505", "longitude=-46.6333",
                "current=" + ClienteOpenMeteo.VARIAVEIS_METEOROLOGICAS, "timezone=America%2FSao_Paulo");
    }

    @Test
    void buscaSerieHorariaComPassadoEPrevisao() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(200, JSON_SERIE);

        RespostaSerieOpenMeteo serie = cliente.buscarSerieHoraria(30, 15);

        assertThat(serie.hourly().time()).containsExactly("2026-10-20T00:00", "2026-10-20T01:00");
        assertThat(serie.hourly().temperatura()).containsExactly(20.0, 21.0);
        assertThat(serie.hourly().probabilidadeChuva()).containsExactly(20, 70);
        assertThat(ClienteOpenMeteo.VARIAVEIS_HORARIAS).contains("precipitation_probability");
    }

    @Test
    void limiteDeRequisicoes() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(429, "{\"error\":true}");

        assertThatThrownBy(cliente::obterDadosAtuais)
                .isInstanceOf(FonteMeteorologicaException.class).hasMessageContaining("429");
    }

    @Test
    void apiIndisponivel() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(503, "Service Unavailable");

        assertThatThrownBy(cliente::obterDadosAtuais)
                .isInstanceOf(FonteMeteorologicaException.class).hasMessageContaining("503");
    }

    @Test
    void respostaInvalida() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(200, "<html>isto não é JSON</html>");

        assertThatThrownBy(cliente::obterDadosAtuais)
                .isInstanceOf(FonteMeteorologicaException.class).hasMessageContaining("JSON");
    }

    @Test
    void respostaSemBlocoCurrent() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(200, "{\"latitude\":-23.5}");

        assertThatThrownBy(cliente::obterDadosAtuais)
                .isInstanceOf(FonteMeteorologicaException.class).hasMessageContaining("current");
    }

    @Test
    void semConexao() {
        // Porta 1 local: ninguém escutando → falha de conexão
        ClienteOpenMeteo cliente = new ClienteOpenMeteo(new ObjectMapper(),
                "http://127.0.0.1:1/v1/forecast", 0, 0, "America/Sao_Paulo", 2);

        assertThatThrownBy(cliente::obterDadosAtuais).isInstanceOf(FonteMeteorologicaException.class);
    }

    @Test
    void previsaoDosAlertasTrazRajadaESensacaoEAceitaValorAusente() throws IOException {
        ClienteOpenMeteo cliente = criarClienteComResposta(200, """
                {"hourly":{"time":["2026-12-23T15:00","2026-12-23T16:00"],"precipitation":[0.0,24.5],"weather_code":[3,95],
                "wind_gusts_10m":[30.1,null],"apparent_temperature":[33.0,31.0],"temperature_2m":[30.0,28.0]}}
                """);

        var horas = cliente.buscarPrevisaoAlerta(new br.com.aps.meteorologia.model.Estacao() {{ setLatitude(-23.5); setLongitude(-47.4); }});

        assertThat(horas).hasSize(2);
        assertThat(horas.get(0).rajadaVento()).isEqualTo(30.1);
        assertThat(horas.get(1).hora()).isEqualTo("2026-12-23T16:00");
        assertThat(horas.get(1).precipitacao()).isEqualTo(24.5);
        assertThat(horas.get(1).codigoClima()).isEqualTo(95);
        assertThat(horas.get(1).rajadaVento()).isNull();
        assertThat(horas.get(1).umidadeRelativa()).isNull();
    }
}
