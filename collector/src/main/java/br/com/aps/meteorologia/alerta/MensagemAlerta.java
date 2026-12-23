package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.TipoAlerta;

import java.util.List;

/** Texto que aparece no celular. {@code marca} faz o aviso novo substituir o anterior do mesmo grupo. */
public record MensagemAlerta(String titulo, String texto, String marca) {

    /** @param alertas do mais grave ao menos grave; o primeiro dá o título */
    static MensagemAlerta criar(String cidade, List<AlertaPrevisto> alertas) {
        AlertaPrevisto principal = alertas.getFirst();
        List<String> outros = alertas.stream().skip(1).map(MensagemAlerta::resumir).toList();
        String texto = descrever(principal) + (outros.isEmpty() ? "" : " Também: " + juntar(outros) + ".");
        String marca = RegrasAlerta.ehImediato(principal.tipo()) ? "agora" : principal.tipo().name().toLowerCase();
        return new MensagemAlerta(nomear(principal.tipo()) + " em " + cidade, texto, marca);
    }

    static MensagemAlerta criarTeste() {
        return new MensagemAlerta("Aviso de teste do Meteora", "Deu certo: os alertas do tempo chegam neste aparelho.", "teste");
    }

    private static String nomear(TipoAlerta tipo) {
        return switch (tipo) {
            case TEMPESTADE -> "Previsão de tempestade";
            case CHUVA_FORTE -> "Previsão de chuva forte";
            case VENTO_FORTE -> "Previsão de vento forte";
            case CALOR_FORTE -> "Calor forte hoje";
            case FRIO_FORTE -> "Frio forte nesta madrugada";
            case AR_SECO -> "Ar muito seco hoje";
        };
    }

    private static String descrever(AlertaPrevisto alerta) {
        long valor = Math.round(alerta.valor());
        String hora = dizerHora(alerta.hora().getHour());
        return switch (alerta.tipo()) {
            case TEMPESTADE -> "Risco de raios por volta %s. Fique em lugar fechado.".formatted(hora);
            case CHUVA_FORTE -> "Até %d mm em uma hora, por volta %s. Evite áreas que alagam.".formatted(valor, hora);
            case VENTO_FORTE -> "Rajadas de até %d km/h por volta %s. Cuidado com galhos e objetos soltos.".formatted(valor, hora);
            case CALOR_FORTE -> "Sensação de até %d °C a partir %s. Beba água e evite esforço no sol.".formatted(valor, hora);
            case FRIO_FORTE -> "Mínima de %d °C. Agasalhe-se e proteja os animais.".formatted(valor);
            case AR_SECO -> "Umidade mínima de %d%%, baixa a partir %s. Beba água e evite exercício na rua.".formatted(valor, hora);
        };
    }

    private static String resumir(AlertaPrevisto alerta) {
        long valor = Math.round(alerta.valor());
        return switch (alerta.tipo()) {
            case TEMPESTADE -> "tempestade";
            case CHUVA_FORTE -> "chuva de até %d mm em uma hora".formatted(valor);
            case VENTO_FORTE -> "rajadas de até %d km/h".formatted(valor);
            case CALOR_FORTE -> "sensação de até %d °C".formatted(valor);
            case FRIO_FORTE -> "mínima de %d °C".formatted(valor);
            case AR_SECO -> "umidade mínima de %d%%".formatted(valor);
        };
    }

    private static String dizerHora(int hora) {
        return (hora == 1 ? "da " : "das ") + hora + "h";
    }

    private static String juntar(List<String> itens) {
        if (itens.size() == 1) return itens.getFirst();
        return String.join(", ", itens.subList(0, itens.size() - 1)) + " e " + itens.getLast();
    }
}
