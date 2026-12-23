package br.com.aps.meteorologia.model;

/** Alertas do tempo, do mais grave ao menos grave. A ordem decide qual vai no título quando vários chegam juntos. */
public enum TipoAlerta {
    TEMPESTADE,
    CHUVA_FORTE,
    VENTO_FORTE,
    CALOR_FORTE,
    FRIO_FORTE,
    AR_SECO
}
