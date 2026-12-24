package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.InscricaoAlerta;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPublicKeySpec;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/** Envia a um serviço de notificações falso e abre a mensagem como o navegador faria (RFC 8291 e 8292). */
class EnvioWebPushTest {

    private static final MensagemAlerta AVISO = new MensagemAlerta("Previsão de tempestade em Sorocaba", "Risco de raios.", "agora", "tempestade");
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private final KeyPair chavesDoServidor = gerarChaves(), chavesDoAparelho = gerarChaves();
    private final byte[] segredo = new byte[16];
    private HttpServer servidor;
    private volatile int resposta = 201;
    private volatile int pedidos;
    private volatile Headers cabecalhos;
    private volatile byte[] corpo;

    @BeforeEach
    void subirServico() throws Exception {
        new SecureRandom().nextBytes(segredo);
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            pedidos++;
            cabecalhos = troca.getRequestHeaders();
            corpo = troca.getRequestBody().readAllBytes();
            troca.sendResponseHeaders(resposta, -1);
            troca.close();
        });
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private EnvioWebPush envio() {
        return new EnvioWebPush(new ObjectMapper(), BASE64_URL.encodeToString(ponto(chavesDoServidor)),
                Base64.getEncoder().encodeToString(chavesDoServidor.getPrivate().getEncoded()), "https://meteora.example", HttpClient.newHttpClient());
    }

    private InscricaoAlerta inscricao() {
        InscricaoAlerta inscricao = new InscricaoAlerta();
        inscricao.setEndpoint("http://127.0.0.1:" + servidor.getAddress().getPort() + "/aparelho");
        inscricao.setChaveP256dh(BASE64_URL.encodeToString(ponto(chavesDoAparelho)));
        inscricao.setChaveAuth(BASE64_URL.encodeToString(segredo));
        return inscricao;
    }

    @Test
    void oAparelhoConsegueAbrirAMensagemEConferirQuemEnviou() throws Exception {
        assertThat(envio().enviar(inscricao(), AVISO, true)).isEqualTo(EnvioAlerta.Resultado.ENTREGUE);

        assertThat(cabecalhos.getFirst("TTL")).isEqualTo("7200");
        assertThat(cabecalhos.getFirst("Urgency")).isEqualTo("high");
        assertThat(cabecalhos.getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(new ObjectMapper().readTree(decifrar(corpo)).get("titulo").asText()).isEqualTo(AVISO.titulo());

        String token = cabecalhos.getFirst("Authorization").replaceFirst("vapid t=", "").split(",")[0].trim();
        String[] partes = token.split("\\.");
        assertThat(new String(Base64.getUrlDecoder().decode(partes[1]), StandardCharsets.UTF_8))
                .contains("\"sub\":\"https://meteora.example\"", "\"aud\":\"http://127.0.0.1:");
        Signature assinatura = Signature.getInstance("SHA256withECDSAinP1363Format");
        assinatura.initVerify(chavesDoServidor.getPublic());
        assinatura.update((partes[0] + "." + partes[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(assinatura.verify(Base64.getUrlDecoder().decode(partes[2]))).isTrue();
    }

    @Test
    void enderecoCanceladoVenceSemInsistir() {
        resposta = 410;
        assertThat(envio().enviar(inscricao(), AVISO, true)).isEqualTo(EnvioAlerta.Resultado.VENCIDA);
        assertThat(pedidos).isEqualTo(1);
    }

    @Test
    void erroPassageiroTentaMaisUmaVezERecusaNao() {
        resposta = 503;
        assertThat(envio().enviar(inscricao(), AVISO, true)).isEqualTo(EnvioAlerta.Resultado.FALHOU);
        assertThat(pedidos).isEqualTo(2);
        resposta = 403;
        assertThat(envio().enviar(inscricao(), AVISO, true)).isEqualTo(EnvioAlerta.Resultado.FALHOU);
        assertThat(pedidos).isEqualTo(3);
    }

    @Test
    void chaveDeAparelhoInvalidaFalhaSoParaEle() {
        InscricaoAlerta estragada = inscricao();
        estragada.setChaveP256dh("AAAA");
        assertThat(envio().enviar(estragada, AVISO, true)).isEqualTo(EnvioAlerta.Resultado.FALHOU);
    }

    @Test
    void semChaveOuComChaveErradaFicaDesligado() {
        assertThat(new EnvioWebPush(new ObjectMapper(), "", "", "https://meteora.example").disponivel()).isFalse();
        assertThat(new EnvioWebPush(new ObjectMapper(), "abc", "não é base64", "https://meteora.example").disponivel()).isFalse();
        assertThat(envio().disponivel()).isTrue();
    }

    // ---- lado do navegador ----

    private String decifrar(byte[] mensagem) throws Exception {
        byte[] sal = Arrays.copyOf(mensagem, 16);
        int tamanhoDaChave = mensagem[20] & 0xff;
        byte[] pontoDoEnvio = Arrays.copyOfRange(mensagem, 21, 21 + tamanhoDaChave);
        byte[] cifrado = Arrays.copyOfRange(mensagem, 21 + tamanhoDaChave, mensagem.length);
        ECPoint ponto = new ECPoint(new BigInteger(1, Arrays.copyOfRange(pontoDoEnvio, 1, 33)), new BigInteger(1, Arrays.copyOfRange(pontoDoEnvio, 33, 65)));
        KeyAgreement acordo = KeyAgreement.getInstance("ECDH");
        acordo.init(chavesDoAparelho.getPrivate());
        acordo.doPhase(KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(ponto, ((ECPublicKey) chavesDoAparelho.getPublic()).getParams())), true);
        byte[] material = derivar(segredo, acordo.generateSecret(), juntar("WebPush: info\0".getBytes(), ponto(chavesDoAparelho), pontoDoEnvio), 32);
        byte[] chave = derivar(sal, material, "Content-Encoding: aes128gcm\0".getBytes(), 16);
        byte[] nonce = derivar(sal, material, "Content-Encoding: nonce\0".getBytes(), 12);
        Cipher cifra = Cipher.getInstance("AES/GCM/NoPadding");
        cifra.init(Cipher.DECRYPT_MODE, new SecretKeySpec(chave, "AES"), new GCMParameterSpec(128, nonce));
        byte[] aberto = cifra.doFinal(cifrado);
        int fim = aberto.length - 1;
        while (aberto[fim] == 0) fim--;
        assertThat(aberto[fim]).isEqualTo((byte) 2); // marca do último registro
        return new String(aberto, 0, fim, StandardCharsets.UTF_8);
    }

    private static byte[] derivar(byte[] sal, byte[] entrada, byte[] contexto, int tamanho) throws Exception {
        return Arrays.copyOf(hmac(hmac(sal, entrada), juntar(contexto, new byte[]{1})), tamanho);
    }

    private static byte[] hmac(byte[] chave, byte[] dados) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(chave, "HmacSHA256"));
        return mac.doFinal(dados);
    }

    private static byte[] juntar(byte[]... partes) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        for (byte[] parte : partes) saida.writeBytes(parte);
        return saida.toByteArray();
    }

    private static KeyPair gerarChaves() {
        try {
            KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
            gerador.initialize(new ECGenParameterSpec("secp256r1"));
            return gerador.generateKeyPair();
        } catch (Exception erro) {
            throw new IllegalStateException(erro);
        }
    }

    /** Chave pública no formato 0x04 + X + Y, usado pelos navegadores. */
    private static byte[] ponto(KeyPair chaves) {
        byte[] x509 = chaves.getPublic().getEncoded();
        return Arrays.copyOfRange(x509, x509.length - 65, x509.length);
    }
}
