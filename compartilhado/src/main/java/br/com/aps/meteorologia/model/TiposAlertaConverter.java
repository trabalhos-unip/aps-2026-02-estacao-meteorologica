package br.com.aps.meteorologia.model;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Guarda os tipos escolhidos em uma coluna só, separados por vírgula. */
@Converter
public class TiposAlertaConverter implements AttributeConverter<Set<TipoAlerta>, String> {

    @Override
    public String convertToDatabaseColumn(Set<TipoAlerta> tipos) {
        return tipos == null ? null : tipos.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }

    @Override
    public Set<TipoAlerta> convertToEntityAttribute(String texto) {
        Set<TipoAlerta> tipos = EnumSet.noneOf(TipoAlerta.class);
        if (texto != null && !texto.isBlank()) Arrays.stream(texto.split(",")).map(TipoAlerta::valueOf).forEach(tipos::add);
        return tipos;
    }
}
