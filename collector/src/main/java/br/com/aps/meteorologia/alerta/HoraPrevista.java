package br.com.aps.meteorologia.alerta;

import java.time.LocalDateTime;

/** Previsão de uma hora, no horário local da cidade. Um valor ausente fica {@code null} e nunca dispara alerta. */
public record HoraPrevista(LocalDateTime hora, Double precipitacao, Integer codigoClima, Double rajadaVento,
                           Double sensacaoTermica, Double temperatura, Integer umidadeRelativa) {
}
