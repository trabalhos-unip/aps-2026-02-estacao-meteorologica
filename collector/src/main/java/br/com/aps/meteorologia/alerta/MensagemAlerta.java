package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.TipoAlerta;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * O que aparece no celular. {@code marca} faz o aviso novo substituir o anterior do mesmo grupo;
 * {@code imagem} é o nome do arquivo em {@code /img/alerts}, sem extensão, que o {@code sw.js} do site mostra ao lado do texto.
 */
public record MensagemAlerta(String titulo, String texto, String marca, String imagem) {

    /** @param alertas do mais grave ao menos grave; o primeiro dá o título */
    static MensagemAlerta criar(String cidade, List<AlertaPrevisto> alertas) {
        AlertaPrevisto principal = alertas.getFirst();
        List<String> outros = alertas.stream().skip(1).map(MensagemAlerta::resumir).toList();
        String texto = descrever(principal) + (outros.isEmpty() ? "" : " Também: " + juntar(outros) + ".");
        String marca = RegrasAlerta.ehImediato(principal.tipo()) ? "agora" : principal.tipo().name().toLowerCase();
        return new MensagemAlerta(nomear(principal.tipo()) + " em " + cidade, texto, marca, escolherImagem(principal.tipo()));
    }

    /** O mesmo texto do alerta de verdade, com valores de exemplo. A marca própria não apaga um alerta real da tela. */
    static MensagemAlerta criarTeste(String cidade, Collection<TipoAlerta> tipos, LocalDateTime agora) {
        MensagemAlerta mensagem = criar(cidade, tipos.stream().sorted().map(tipo -> exemplificar(tipo, agora)).toList());
        return new MensagemAlerta(mensagem.titulo(), mensagem.texto(), "teste", mensagem.imagem());
    }

    private static AlertaPrevisto exemplificar(TipoAlerta tipo, LocalDateTime agora) {
        LocalDateTime logo = agora.plusHours(1);
        return switch (tipo) {
            case TEMPESTADE -> new AlertaPrevisto(tipo, logo, 95);
            case CHUVA_FORTE -> new AlertaPrevisto(tipo, logo, 25);
            case VENTO_FORTE -> new AlertaPrevisto(tipo, logo, 70);
            case CALOR_FORTE -> new AlertaPrevisto(tipo, agora.withHour(13), 42);
            case FRIO_FORTE -> new AlertaPrevisto(tipo, agora.withHour(5), 6);
            case AR_SECO -> new AlertaPrevisto(tipo, agora.withHour(14), 18);
        };
    }

    private static String escolherImagem(TipoAlerta tipo) {
        return tipo.name().toLowerCase().replace('_', '-');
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
