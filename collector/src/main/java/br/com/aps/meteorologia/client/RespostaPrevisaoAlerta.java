package br.com.aps.meteorologia.client;

import br.com.aps.meteorologia.alerta.HoraPrevista;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

/** Previsão horária da Forecast API só com as medidas usadas nos alertas. */
@JsonIgnoreProperties(ignoreUnknown = true)
record RespostaPrevisaoAlerta(Horas hourly) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Horas(
            List<String> time,
            List<Double> precipitation,
            @JsonProperty("weather_code") List<Integer> codigoClima,
            @JsonProperty("wind_gusts_10m") List<Double> rajadaVento,
            @JsonProperty("apparent_temperature") List<Double> sensacaoTermica,
            @JsonProperty("temperature_2m") List<Double> temperatura,
            @JsonProperty("relative_humidity_2m") List<Integer> umidadeRelativa) {

        List<HoraPrevista> paraHoras() {
            return IntStream.range(0, time.size()).mapToObj(indice -> new HoraPrevista(
                    LocalDateTime.parse(time.get(indice)), valor(precipitation, indice), valor(codigoClima, indice),
                    valor(rajadaVento, indice), valor(sensacaoTermica, indice), valor(temperatura, indice),
                    valor(umidadeRelativa, indice))).toList();
        }

        private static <T> T valor(List<T> valores, int indice) {
            return valores != null && indice < valores.size() ? valores.get(indice) : null;
        }
    }
}
