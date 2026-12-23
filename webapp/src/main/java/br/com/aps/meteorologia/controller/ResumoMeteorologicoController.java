package br.com.aps.meteorologia.controller;

import br.com.aps.meteorologia.dao.ResumoDiarioMeteorologicoDAO;
import br.com.aps.meteorologia.dao.ResumoHorarioMeteorologicoDAO;
import br.com.aps.meteorologia.dto.ResumoHorarioMeteorologicoDTO;
import br.com.aps.meteorologia.service.EstacaoNaoEncontradaException;
import br.com.aps.meteorologia.service.EstacoesEmUsoService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/** APIs de histórico e previsão da cidade pedida; nunca combinam cidades. */
@RestController
public class ResumoMeteorologicoController {
    private final ResumoDiarioMeteorologicoDAO diarios; private final ResumoHorarioMeteorologicoDAO horarios;
    private final EstacoesEmUsoService estacoes; private final ZoneId zona;

    public ResumoMeteorologicoController(ResumoDiarioMeteorologicoDAO diarios, ResumoHorarioMeteorologicoDAO horarios, EstacoesEmUsoService estacoes,
            @Value("${openmeteo.timezone}") String timezone) {
        this.diarios = diarios; this.horarios = horarios; this.estacoes = estacoes; this.zona = ZoneId.of(timezone);
    }

    @GetMapping("/api/resumos-diarios/historico")
    public List<?> historicoDiario(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) String cidade, @RequestParam(required = false) String estado) {
        return diarios.buscarHistorico(estacaoId(cidade, estado), inicio, fim);
    }

    @GetMapping("/api/resumos-diarios/previsoes")
    public List<?> previsoes(@RequestParam(defaultValue = "5") int dias,
            @RequestParam(required = false) String cidade, @RequestParam(required = false) String estado) {
        if (dias < 1 || dias > 16) throw new IllegalArgumentException("dias deve estar entre 1 e 16");
        return diarios.buscarPrevisoes(estacaoId(cidade, estado), LocalDate.now(zona), dias);
    }

    @GetMapping("/api/resumos-horarios/historico")
    public List<ResumoHorarioMeteorologicoDTO> historicoHorario(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
                                                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim,
            @RequestParam(required = false) String cidade, @RequestParam(required = false) String estado) {
        return horarios.buscarHistorico(estacaoId(cidade, estado), inicio, fim).stream().map(ResumoHorarioMeteorologicoDTO::de).toList();
    }

    @GetMapping("/api/resumos-horarios/previsoes")
    public List<ResumoHorarioMeteorologicoDTO> previsoesHorarias(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime inicio,
                                                                   @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fim,
            @RequestParam(required = false) String cidade, @RequestParam(required = false) String estado) {
        return horarios.buscarPrevisoes(estacaoId(cidade, estado), inicio, fim).stream().map(ResumoHorarioMeteorologicoDTO::de).toList();
    }

    private Long estacaoId(String cidade, String estado) {
        return estacoes.localizar(cidade, estado).orElseThrow(() -> new IllegalArgumentException("Nenhuma estação ativa")).getId();
    }

    /** Parâmetro fora do intervalo ou estação ausente: 400 com a mensagem, em vez de 500. */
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
}
