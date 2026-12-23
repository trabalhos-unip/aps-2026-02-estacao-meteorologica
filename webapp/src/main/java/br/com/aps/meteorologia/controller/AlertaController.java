package br.com.aps.meteorologia.controller;

import br.com.aps.meteorologia.alerta.AlertasIndisponiveisException;
import br.com.aps.meteorologia.alerta.InscricaoAlertaService;
import br.com.aps.meteorologia.alerta.InscricaoNaoEncontradaException;
import br.com.aps.meteorologia.alerta.LimitePorVisitante;
import br.com.aps.meteorologia.service.EstacaoNaoEncontradaException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Alertas do tempo no aparelho de cada visitante. O endereço de envio vai sempre no corpo do pedido,
 * porque quem o conhece consegue mexer na inscrição e endereços de página acabam em logs.
 */
@RestController
@RequestMapping("/api/v1/alertas")
public class AlertaController {

    private final InscricaoAlertaService inscricoes;
    private final LimitePorVisitante limite;

    public AlertaController(InscricaoAlertaService inscricoes, LimitePorVisitante limite) {
        this.inscricoes = inscricoes;
        this.limite = limite;
    }

    @GetMapping("/configuracao")
    public Configuracao configuracao() {
        return new Configuracao(inscricoes.obterChavePublica().orElse(null));
    }

    @PutMapping("/inscricao")
    public ResponseEntity<Object> inscrever(@RequestBody InscricaoAlertaService.Pedido pedido, HttpServletRequest requisicao) {
        return limitar(requisicao, () -> { inscricoes.inscrever(pedido); return ResponseEntity.noContent().build(); });
    }

    @DeleteMapping("/inscricao")
    public ResponseEntity<Object> cancelar(@RequestBody Aparelho pedido, HttpServletRequest requisicao) {
        return limitar(requisicao, () -> { inscricoes.cancelar(pedido.endpoint()); return ResponseEntity.noContent().build(); });
    }

    /** 202: o pedido foi aceito, e quem envia é o coletor. */
    @PostMapping("/teste")
    public ResponseEntity<Object> testar(@RequestBody Aparelho pedido, HttpServletRequest requisicao) {
        return limitar(requisicao, () -> { inscricoes.pedirTeste(pedido.endpoint()); return ResponseEntity.accepted().build(); });
    }

    private ResponseEntity<Object> limitar(HttpServletRequest requisicao, Supplier<ResponseEntity<Object>> acao) {
        if (limite.permitir(identificar(requisicao))) return acao.get();
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", "60")
                .body(Map.of("erro", "Muitas mudanças seguidas. Espere um minuto e tente de novo."));
    }

    /** Em produção todo pedido passa pelo Caddy, que descarta o cabeçalho do visitante e escreve o endereço real. */
    private static String identificar(HttpServletRequest requisicao) {
        String encaminhado = requisicao.getHeader("X-Forwarded-For");
        if (encaminhado == null || encaminhado.isBlank()) return requisicao.getRemoteAddr();
        return encaminhado.substring(encaminhado.lastIndexOf(',') + 1).trim();
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String, String>> invalido(Exception erro) {
        String mensagem = erro instanceof IllegalArgumentException ? erro.getMessage() : "Pedido inválido";
        return ResponseEntity.badRequest().body(Map.of("erro", mensagem));
    }

    @ExceptionHandler({EstacaoNaoEncontradaException.class, InscricaoNaoEncontradaException.class})
    public ResponseEntity<Map<String, String>> naoEncontrado(RuntimeException erro) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", erro.getMessage()));
    }

    @ExceptionHandler(AlertasIndisponiveisException.class)
    public ResponseEntity<Map<String, String>> indisponivel(AlertasIndisponiveisException erro) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("erro", erro.getMessage()));
    }

    /** @param chavePublica null quando o servidor não envia alertas */
    public record Configuracao(String chavePublica) {}

    public record Aparelho(String endpoint) {}
}
