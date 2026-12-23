package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.TipoAlerta;

import java.time.LocalDateTime;

/** Um alerta que a previsão justifica, com a hora em que começa e o valor mais forte. */
public record AlertaPrevisto(TipoAlerta tipo, LocalDateTime hora, double valor) {
}
