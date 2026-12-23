package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.Estacao;

import java.util.List;

/** Previsão de hoje e de amanhã, hora a hora, usada só para decidir os alertas. */
public interface FontePrevisaoAlerta {

    List<HoraPrevista> buscarPrevisaoAlerta(Estacao estacao);
}
