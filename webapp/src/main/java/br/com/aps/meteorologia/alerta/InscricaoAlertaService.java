package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.dao.IAlertaDAO;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.model.TipoAlerta;
import br.com.aps.meteorologia.service.EstacaoNaoEncontradaException;
import br.com.aps.meteorologia.service.EstacoesEmUsoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Liga e desliga os alertas de um aparelho. Quem envia é o coletor. */
@Service
public class InscricaoAlertaService {

    /**
     * Serviços de notificação dos navegadores. O servidor fará pedidos ao endereço recebido: sem esta lista,
     * qualquer pessoa poderia apontar os envios para a rede interna ou para um site de terceiros.
     */
    private static final Set<String> SERVICOS = Set.of("fcm.googleapis.com", "updates.push.services.mozilla.com");
    private static final List<String> DOMINIOS_DE_SERVICO = List.of(".push.apple.com", ".notify.windows.com");
    private static final int TAMANHO_MAXIMO_ENDPOINT = 1024;
    private static final int BYTES_P256DH = 65;
    private static final int BYTES_AUTH = 16;

    private final IAlertaDAO alertas;
    private final EstacoesEmUsoService estacoes;
    private final String chavePublica;
    private final IAlertaDAO.Limites limites;
    private final Clock relogio;

    @Autowired
    public InscricaoAlertaService(IAlertaDAO alertas, EstacoesEmUsoService estacoes,
                                  @Value("${alerta.chave-publica}") String chavePublica,
                                  @Value("${alerta.limite-inscricoes}") int limiteInscricoes,
                                  @Value("${alerta.limite-cidades}") int limiteCidades) {
        this(alertas, estacoes, chavePublica, new IAlertaDAO.Limites(limiteInscricoes, limiteCidades), Clock.systemUTC());
    }

    InscricaoAlertaService(IAlertaDAO alertas, EstacoesEmUsoService estacoes, String chavePublica,
                           IAlertaDAO.Limites limites, Clock relogio) {
        this.alertas = alertas;
        this.estacoes = estacoes;
        this.chavePublica = chavePublica;
        this.limites = limites;
        this.relogio = relogio;
    }

    /** Vazio enquanto o servidor não tiver chaves de envio: o site não oferece alertas. */
    public Optional<String> obterChavePublica() {
        return chavePublica.isBlank() ? Optional.empty() : Optional.of(chavePublica);
    }

    public void inscrever(Pedido pedido) {
        exigirEnvioDisponivel();
        InscricaoAlerta inscricao = new InscricaoAlerta();
        inscricao.setEndpoint(validarEndpoint(pedido.endpoint()));
        inscricao.setChaveP256dh(validarChave(pedido.p256dh(), BYTES_P256DH));
        inscricao.setChaveAuth(validarChave(pedido.auth(), BYTES_AUTH));
        inscricao.setTipos(validarTipos(pedido.tipos()));
        inscricao.setEstacaoId(estacoes.localizar(pedido.cidade(), pedido.estado()).map(Estacao::getId)
                .orElseThrow(() -> new EstacaoNaoEncontradaException("Esta cidade ainda não foi cadastrada")));
        // o banco guarda até microssegundos
        inscricao.setAtualizadaEm(relogio.instant().truncatedTo(ChronoUnit.MICROS));
        if (!alertas.salvarInscricao(inscricao, limites)) {
            throw new AlertasIndisponiveisException("O limite de alertas do Meteora foi atingido. Tente de novo mais tarde.");
        }
    }

    public void cancelar(String endpoint) {
        alertas.removerInscricao(validarEndpoint(endpoint));
    }

    /** O coletor envia em alguns segundos, só para este aparelho. */
    public void pedirTeste(String endpoint) {
        exigirEnvioDisponivel();
        if (!alertas.pedirTeste(validarEndpoint(endpoint), relogio.instant().truncatedTo(ChronoUnit.MICROS))) {
            throw new InscricaoNaoEncontradaException("Os alertas não estão ligados neste aparelho");
        }
    }

    private void exigirEnvioDisponivel() {
        if (obterChavePublica().isEmpty()) throw new AlertasIndisponiveisException("Os alertas não estão disponíveis agora");
    }

    private static String validarEndpoint(String endpoint) {
        if (endpoint == null || endpoint.length() > TAMANHO_MAXIMO_ENDPOINT) throw enderecoInvalido();
        URI endereco;
        try {
            endereco = URI.create(endpoint);
        } catch (IllegalArgumentException erro) {
            throw enderecoInvalido();
        }
        String servico = endereco.getHost();
        boolean conhecido = servico != null
                && (SERVICOS.contains(servico) || DOMINIOS_DE_SERVICO.stream().anyMatch(servico::endsWith));
        boolean portaPadrao = endereco.getPort() == -1 || endereco.getPort() == 443;
        if (!conhecido || !portaPadrao || !"https".equals(endereco.getScheme()) || endereco.getRawUserInfo() != null) throw enderecoInvalido();
        return endpoint;
    }

    private static IllegalArgumentException enderecoInvalido() {
        return new IllegalArgumentException("Este navegador usa um serviço de notificações que o Meteora não atende");
    }

    private static String validarChave(String chave, int bytes) {
        try {
            if (chave != null && Base64.getUrlDecoder().decode(chave).length == bytes) return chave;
        } catch (IllegalArgumentException erro) {
            // cai na mesma resposta de chave com tamanho errado
        }
        throw new IllegalArgumentException("Inscrição incompleta. Desligue e ligue os alertas de novo.");
    }

    private static Set<TipoAlerta> validarTipos(List<String> nomes) {
        Set<TipoAlerta> tipos = EnumSet.noneOf(TipoAlerta.class);
        try {
            if (nomes != null) nomes.forEach(nome -> tipos.add(TipoAlerta.valueOf(nome)));
        } catch (IllegalArgumentException | NullPointerException erro) {
            throw new IllegalArgumentException("Tipo de alerta desconhecido");
        }
        if (tipos.isEmpty()) throw new IllegalArgumentException("Escolha pelo menos um tipo de alerta");
        return tipos;
    }

    public record Pedido(String endpoint, String p256dh, String auth, String cidade, String estado, List<String> tipos) {}
}
