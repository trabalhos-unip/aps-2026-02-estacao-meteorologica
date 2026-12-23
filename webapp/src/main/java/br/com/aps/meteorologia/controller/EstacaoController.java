package br.com.aps.meteorologia.controller;

import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.service.EstacaoNaoEncontradaException;
import br.com.aps.meteorologia.service.EstacoesEmUsoService;
import br.com.aps.meteorologia.service.GeocodificacaoOpenMeteoService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Abre a estação da cidade de cada visitante. Quem lembra a escolha é o navegador, não o servidor. */
@RestController
@RequestMapping("/api/estacao")
public class EstacaoController {
    private final EstacoesEmUsoService estacoes;
    private final GeocodificacaoOpenMeteoService geocodificacao;

    public EstacaoController(EstacoesEmUsoService estacoes, GeocodificacaoOpenMeteoService geocodificacao) {
        this.estacoes = estacoes;
        this.geocodificacao = geocodificacao;
    }

    /** Sem cidade, devolve a estação padrão. */
    @GetMapping
    public Estacao abrir(@RequestParam(required = false) String cidade, @RequestParam(required = false) String estado) {
        return estacoes.abrir(cidade, estado);
    }

    @PostMapping
    public Estacao selecionar(@RequestBody SolicitarEstacao pedido) {
        return estacoes.selecionar(pedido.cidade(), pedido.estado());
    }

    @GetMapping("/sugestoes")
    public List<GeocodificacaoOpenMeteoService.Sugestao> sugestoes(
            @RequestParam String termo, @RequestParam(required = false) String estado) {
        return geocodificacao.buscarSugestoesBrasil(termo, estado);
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(IllegalArgumentException.class)
    public Map<String, String> erro(IllegalArgumentException e) {
        return Map.of("erro", e.getMessage());
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(EstacaoNaoEncontradaException.class)
    public Map<String, String> naoEncontrada(EstacaoNaoEncontradaException e) {
        return Map.of("erro", e.getMessage());
    }

    public record SolicitarEstacao(String cidade, String estado) {}
}
