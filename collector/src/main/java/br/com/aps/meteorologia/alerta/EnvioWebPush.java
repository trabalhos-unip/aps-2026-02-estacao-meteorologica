package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.InscricaoAlerta;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zerodeplibs.webpush.PushSubscription;
import com.zerodeplibs.webpush.VAPIDKeyPair;
import com.zerodeplibs.webpush.VAPIDKeyPairs;
import com.zerodeplibs.webpush.httpclient.StandardHttpClientRequestPreparer;
import com.zerodeplibs.webpush.key.PrivateKeySources;
import com.zerodeplibs.webpush.key.PublicKeySources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/** Envia pelo serviço de notificações do navegador (Google, Apple, Mozilla ou Microsoft), com o conteúdo cifrado. */
@Component
public class EnvioWebPush implements EnvioAlerta {

    private static final Logger LOG = LoggerFactory.getLogger(EnvioWebPush.class);
    private static final Duration TEMPO_LIMITE = Duration.ofSeconds(8);
    private static final int TENTATIVAS = 2;

    private final ObjectMapper conversorJson;
    private final VAPIDKeyPair chaves;
    private final String contato;
    private final HttpClient clienteHttp;

    @Autowired
    public EnvioWebPush(ObjectMapper conversorJson, @Value("${alerta.chave-publica}") String chavePublica,
                        @Value("${alerta.chave-privada}") String chavePrivada, @Value("${alerta.contato}") String contato) {
        // sem seguir redirecionamentos: o destino é só o endereço conferido na inscrição
        this(conversorJson, chavePublica, chavePrivada, contato,
                HttpClient.newBuilder().connectTimeout(TEMPO_LIMITE).followRedirects(HttpClient.Redirect.NEVER).build());
    }

    EnvioWebPush(ObjectMapper conversorJson, String chavePublica, String chavePrivada, String contato, HttpClient clienteHttp) {
        this.conversorJson = conversorJson;
        this.contato = contato;
        this.clienteHttp = clienteHttp;
        this.chaves = carregarChaves(chavePublica, chavePrivada);
    }

    private static VAPIDKeyPair carregarChaves(String publica, String privada) {
        if (publica.isBlank() || privada.isBlank()) {
            LOG.info("Alertas desligados: as chaves de envio não estão configuradas");
            return null;
        }
        try {
            return VAPIDKeyPairs.of(PrivateKeySources.ofPKCS8Bytes(Base64.getDecoder().decode(privada)),
                    PublicKeySources.ofUncompressedBytes(Base64.getUrlDecoder().decode(publica)));
        } catch (RuntimeException erro) {
            // chave errada desliga os alertas, mas não pode parar a coleta; o conteúdo da chave não vai para o log
            LOG.error("Alertas desligados: as chaves de envio são inválidas ({})", erro.getClass().getSimpleName());
            return null;
        }
    }

    @Override
    public boolean disponivel() {
        return chaves != null;
    }

    @Override
    public Resultado enviar(InscricaoAlerta inscricao, MensagemAlerta mensagem, boolean urgente) {
        try {
            HttpRequest pedido = preparar(inscricao, mensagem, urgente);
            for (int tentativa = 1; ; tentativa++) {
                Resultado resultado = tentarEnviar(pedido, inscricao);
                if (resultado != null) return resultado;
                if (tentativa == TENTATIVAS) return Resultado.FALHOU;
            }
        } catch (InterruptedException erro) {
            Thread.currentThread().interrupt();
            return Resultado.FALHOU;
        } catch (JsonProcessingException | RuntimeException erro) {
            LOG.warn("Alerta da inscrição {} não enviado: {}", inscricao.getId(), erro.getClass().getSimpleName());
            return Resultado.FALHOU;
        }
    }

    /** Devolve null quando vale tentar de novo: queda de rede ou erro passageiro do serviço. */
    private Resultado tentarEnviar(HttpRequest pedido, InscricaoAlerta inscricao) throws InterruptedException {
        try {
            int codigo = clienteHttp.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (codigo >= 200 && codigo < 300) return Resultado.ENTREGUE;
            if (codigo == 404 || codigo == 410) return Resultado.VENCIDA;
            LOG.warn("Serviço de notificações respondeu HTTP {} para a inscrição {}", codigo, inscricao.getId());
            return codigo >= 500 ? null : Resultado.FALHOU;
        } catch (IOException erro) {
            LOG.warn("Falha de rede ao enviar o alerta da inscrição {}: {}", inscricao.getId(), erro.getClass().getSimpleName());
            return null;
        }
    }

    private HttpRequest preparar(InscricaoAlerta inscricao, MensagemAlerta mensagem, boolean urgente) throws JsonProcessingException {
        PushSubscription.Keys chavesDoAparelho = new PushSubscription.Keys();
        chavesDoAparelho.setP256dh(inscricao.getChaveP256dh());
        chavesDoAparelho.setAuth(inscricao.getChaveAuth());
        PushSubscription destino = new PushSubscription();
        destino.setEndpoint(inscricao.getEndpoint());
        destino.setKeys(chavesDoAparelho);
        var preparo = StandardHttpClientRequestPreparer.getBuilder()
                .pushSubscription(destino)
                .vapidJWTExpiresAfter(1, TimeUnit.HOURS)
                .vapidJWTSubject(contato)
                .pushMessage(conversorJson.writeValueAsString(mensagem))
                // celular desligado: depois deste prazo o aviso perdeu o sentido e é descartado
                .ttl(urgente ? 2 : 8, TimeUnit.HOURS);
        return (urgente ? preparo.urgencyHigh() : preparo.urgencyNormal()).build(chaves)
                .toRequestBuilder().timeout(TEMPO_LIMITE).build();
    }
}
