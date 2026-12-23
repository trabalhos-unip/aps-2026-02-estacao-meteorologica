package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.client.FonteMeteorologicaException;
import br.com.aps.meteorologia.dao.IAlertaDAO;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.service.AgendaPorEstacao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Confere a previsão das cidades com aparelhos inscritos e envia os alertas que ela justifica.
 * A consulta é própria e leve: a cidade não precisa estar na coleta completa do site.
 */
@Service
public class AlertaService {

    private static final Logger LOG = LoggerFactory.getLogger(AlertaService.class);
    private static final Duration VALIDADE_DO_TESTE = Duration.ofMinutes(5);

    private final FontePrevisaoAlerta fonte;
    private final EnvioAlerta envio;
    private final IAlertaDAO alertas;
    private final AgendaPorEstacao agenda;
    private final Clock relogio;

    @Autowired
    public AlertaService(FontePrevisaoAlerta fonte, EnvioAlerta envio, IAlertaDAO alertas,
                         @Value("${alerta.intervalo}") Duration intervalo) {
        this(fonte, envio, alertas, intervalo, Clock.systemUTC());
    }

    AlertaService(FontePrevisaoAlerta fonte, EnvioAlerta envio, IAlertaDAO alertas, Duration intervalo, Clock relogio) {
        this.fonte = fonte;
        this.envio = envio;
        this.alertas = alertas;
        this.agenda = new AgendaPorEstacao(intervalo);
        this.relogio = relogio;
    }

    /** Uma cidade por vez, para não prender a coleta nem somar consultas. */
    @Scheduled(fixedDelayString = "${alerta.verificacao-ms}", initialDelayString = "${alerta.verificacao-ms}")
    public void verificarPendente() {
        if (!envio.disponivel()) return;
        try {
            agenda.proxima(alertas.buscarEstacoesComInscricao(), relogio.instant()).ifPresent(this::verificar);
        } catch (RuntimeException erro) {
            LOG.warn("Verificação dos alertas ignorada: {}", erro.getMessage());
        }
    }

    /** Avisos de teste pedidos em Ajustes: o texto real dos tipos marcados, com valores de exemplo. Vão só para o aparelho que pediu e não contam como alerta enviado. */
    @Scheduled(fixedDelayString = "${alerta.teste-ms}", initialDelayString = "${alerta.teste-ms}")
    public void enviarTestes() {
        if (!envio.disponivel()) return;
        try {
            List<InscricaoAlerta> pedidos = alertas.retirarTestesPendentes(relogio.instant().minus(VALIDADE_DO_TESTE));
            if (pedidos.isEmpty()) return;
            Map<Long, Estacao> estacoes = alertas.buscarEstacoesComInscricao().stream()
                    .collect(Collectors.toMap(Estacao::getId, Function.identity()));
            for (InscricaoAlerta inscricao : pedidos) {
                Estacao estacao = estacoes.get(inscricao.getEstacaoId());
                if (estacao == null) continue; // desligou os alertas depois do toque
                MensagemAlerta exemplo = MensagemAlerta.criarTeste(estacao.getCidade(), inscricao.getTipos(), calcularHoraLocal(estacao, relogio.instant()));
                LOG.info("Aviso de teste para a inscrição {}: {}", inscricao.getId(),
                        entregar(inscricao, exemplo, true) ? "entregue" : "não entregue");
            }
        } catch (RuntimeException erro) {
            LOG.warn("Avisos de teste ignorados: {}", erro.getMessage());
        }
    }

    private void verificar(Estacao estacao) {
        Instant agora = relogio.instant();
        agenda.adiar(estacao.getId(), agora); // só vale o prazo normal se tudo abaixo der certo
        try {
            List<AlertaPrevisto> previstos = RegrasAlerta.avaliar(fonte.buscarPrevisaoAlerta(estacao), calcularHoraLocal(estacao, agora));
            if (!previstos.isEmpty()) avisar(estacao, previstos, agora);
            agenda.concluir(estacao.getId(), agora);
        } catch (FonteMeteorologicaException erro) {
            LOG.warn("Alertas de {} ignorados — falha na API: {}", estacao.getCidade(), erro.getMessage());
        }
    }

    private static LocalDateTime calcularHoraLocal(Estacao estacao, Instant agora) {
        return LocalDateTime.ofInstant(agora, ZoneId.of(estacao.getFusoHorario()));
    }

    private void avisar(Estacao estacao, List<AlertaPrevisto> previstos, Instant agora) {
        List<InscricaoAlerta> inscricoes = alertas.buscarInscricoes(estacao.getId());
        // só reserva o que alguém pediu: assim quem marcar o tipo depois ainda recebe
        List<AlertaPrevisto> novos = previstos.stream()
                .filter(alerta -> inscricoes.stream().anyMatch(inscricao -> inscricao.getTipos().contains(alerta.tipo())))
                .filter(alerta -> alertas.reservarEnvio(estacao.getId(), alerta.tipo(), agora, agora.minus(RegrasAlerta.intervaloMinimo(alerta.tipo()))))
                .toList();
        if (novos.isEmpty()) return;

        int entregues = 0;
        for (InscricaoAlerta inscricao : inscricoes) {
            if (enviar(estacao, inscricao, novos)) entregues++;
        }
        LOG.info("Alertas de {}: {} para {} de {} aparelhos", estacao.getCidade(),
                novos.stream().map(alerta -> alerta.tipo().name()).toList(), entregues, inscricoes.size());
    }

    private boolean enviar(Estacao estacao, InscricaoAlerta inscricao, List<AlertaPrevisto> novos) {
        List<AlertaPrevisto> escolhidos = novos.stream().filter(alerta -> inscricao.getTipos().contains(alerta.tipo())).toList();
        if (escolhidos.isEmpty()) return false;
        boolean urgente = RegrasAlerta.ehImediato(escolhidos.getFirst().tipo());
        return entregar(inscricao, MensagemAlerta.criar(estacao.getCidade(), escolhidos), urgente);
    }

    private boolean entregar(InscricaoAlerta inscricao, MensagemAlerta mensagem, boolean urgente) {
        return switch (envio.enviar(inscricao, mensagem, urgente)) {
            case ENTREGUE -> true;
            case VENCIDA -> { alertas.removerInscricao(inscricao.getEndpoint()); yield false; }
            case FALHOU -> false;
        };
    }
}
