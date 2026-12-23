package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.dao.IEstacaoDAO;
import br.com.aps.meteorologia.model.Estacao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Cada visitante escolhe a própria cidade e a informa em cada pedido; o servidor não guarda a escolha.
 * Aqui ficam só as cidades abertas por alguém, para o coletor atualizar essas e deixar de lado as abandonadas.
 */
@Service
public class EstacoesEmUsoService {

    private static final Logger LOG = LoggerFactory.getLogger(EstacoesEmUsoService.class);

    private final IEstacaoDAO estacoes;
    private final GeocodificacaoOpenMeteoService geocodificacao;
    private final String cidadePadrao;
    private final String estadoPadrao;
    private final Duration tempoSemUso;
    private final int limiteEmUso;
    private final Clock relogio;
    private final Map<Long, Instant> ultimoUso = new HashMap<>();

    @Autowired
    public EstacoesEmUsoService(IEstacaoDAO estacoes, GeocodificacaoOpenMeteoService geocodificacao,
                                @Value("${estacao.cidade}") String cidadePadrao, @Value("${estacao.estado}") String estadoPadrao,
                                @Value("${estacao.tempo-sem-uso}") Duration tempoSemUso, @Value("${estacao.limite-em-uso}") int limiteEmUso) {
        this(estacoes, geocodificacao, cidadePadrao, estadoPadrao, tempoSemUso, limiteEmUso, Clock.systemUTC());
    }

    EstacoesEmUsoService(IEstacaoDAO estacoes, GeocodificacaoOpenMeteoService geocodificacao, String cidadePadrao,
                         String estadoPadrao, Duration tempoSemUso, int limiteEmUso, Clock relogio) {
        this.estacoes = estacoes;
        this.geocodificacao = geocodificacao;
        this.cidadePadrao = cidadePadrao;
        this.estadoPadrao = estadoPadrao;
        this.tempoSemUso = tempoSemUso;
        this.limiteEmUso = limiteEmUso;
        this.relogio = relogio;
    }

    /** Estação da cidade pedida. Sem cidade, a padrão; vazio só enquanto o coletor ainda não cadastrou a padrão. */
    public Optional<Estacao> localizar(String cidade, String estado) {
        if (vazio(cidade) && vazio(estado)) return estacoes.buscarPorCidadeEEstado(cidadePadrao, estadoPadrao);
        validar(cidade, estado);
        return Optional.of(estacoes.buscarPorCidadeEEstado(cidade, estado)
                .orElseThrow(() -> new EstacaoNaoEncontradaException("Esta cidade ainda não foi cadastrada")));
    }

    /** Localiza a estação e avisa o coletor de que há alguém olhando para ela. */
    public Estacao abrir(String cidade, String estado) {
        Estacao estacao = localizar(cidade, estado).orElseThrow(() -> new IllegalArgumentException("Nenhuma estação ativa"));
        registrarUso(estacao);
        return estacao;
    }

    /** Abre a cidade e, se for a primeira vez dela, cadastra a estação. As cidades dos outros visitantes não mudam. */
    public Estacao selecionar(String cidade, String estado) {
        validar(cidade, estado);
        Estacao estacao = estacoes.buscarPorCidadeEEstado(cidade, estado).orElseGet(() -> cadastrar(cidade, estado));
        registrarUso(estacao);
        return estacao;
    }

    private Estacao cadastrar(String cidade, String estado) {
        var local = geocodificacao.localizarBrasil(cidade, estado);
        try {
            return estacoes.salvarEAtivar(local.cidade(), local.estado(), local.latitude(), local.longitude(), local.fusoHorario());
        } catch (RuntimeException erro) {
            // dois visitantes podem cadastrar a mesma cidade no mesmo instante: vale a que entrou primeiro
            return estacoes.buscarPorCidadeEEstado(local.cidade(), local.estado()).orElseThrow(() -> erro);
        }
    }

    private synchronized void registrarUso(Estacao estacao) {
        // sem uso anterior, confirma no banco: ela pode ter saído da coleta entre a leitura e este ponto
        boolean jaEmUso = ultimoUso.put(estacao.getId(), relogio.instant()) != null;
        if (jaEmUso && estacao.isAtiva()) return;
        estacoes.definirAtiva(estacao.getId(), true);
        estacao.setAtiva(true);
    }

    /** Tira da coleta as cidades que ninguém abre há algum tempo. Os dados delas continuam no banco. */
    @Scheduled(fixedDelayString = "${estacao.verificacao-uso-ms}", initialDelayString = "${estacao.verificacao-uso-ms}")
    public synchronized void liberarSemUso() {
        try {
            Instant agora = relogio.instant();
            Long padrao = estacoes.buscarPorCidadeEEstado(cidadePadrao, estadoPadrao).map(Estacao::getId).orElse(null);
            List<Long> maisRecentes = new ArrayList<>(estacoes.buscarAtivas().stream().map(Estacao::getId).filter(id -> !id.equals(padrao)).toList());
            // depois de reiniciar não se sabe quando foi o último uso: a contagem recomeça agora
            maisRecentes.forEach(id -> ultimoUso.putIfAbsent(id, agora));
            maisRecentes.sort(Comparator.comparing((Long id) -> ultimoUso.get(id)).reversed());
            for (int posicao = 0; posicao < maisRecentes.size(); posicao++) {
                Long id = maisRecentes.get(posicao);
                // o limite protege a cota da Open-Meteo e a memória da VM; a padrão ocupa uma das vagas
                if (posicao < limiteEmUso - 1 && ultimoUso.get(id).plus(tempoSemUso).isAfter(agora)) continue;
                estacoes.definirAtiva(id, false);
                ultimoUso.remove(id);
            }
        } catch (RuntimeException erro) {
            LOG.warn("Verificação das cidades em uso ignorada: {}", erro.getMessage());
        }
    }

    private static boolean vazio(String valor) { return valor == null || valor.isBlank(); }

    private static void validar(String cidade, String estado) {
        if (vazio(cidade)) throw new IllegalArgumentException("Informe a cidade");
        if (estado == null || !estado.trim().matches("(?i)[a-z]{2}")) {
            throw new IllegalArgumentException("Informe a sigla do estado, por exemplo SP");
        }
    }
}
