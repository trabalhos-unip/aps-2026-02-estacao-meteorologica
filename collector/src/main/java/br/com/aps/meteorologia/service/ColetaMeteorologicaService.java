package br.com.aps.meteorologia.service;

import br.com.aps.meteorologia.client.DadosMeteorologicosAtuais;
import br.com.aps.meteorologia.client.FonteMeteorologicaException;
import br.com.aps.meteorologia.client.IFonteMeteorologica;
import br.com.aps.meteorologia.dao.ILeituraMeteorologicaDAO;
import br.com.aps.meteorologia.dao.ILogColetaDAO;
import br.com.aps.meteorologia.dao.PersistenciaException;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.LeituraMeteorologica;
import br.com.aps.meteorologia.model.LogColeta;
import br.com.aps.meteorologia.model.StatusColeta;
import br.com.aps.meteorologia.model.TipoErroColeta;
import br.com.aps.meteorologia.util.DataHoraUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Orquestra a obtenção, conversão e persistência de cada leitura meteorológica. */
@Service
public class ColetaMeteorologicaService {

    private static final Logger LOG = LoggerFactory.getLogger(ColetaMeteorologicaService.class);
    private static final int TAMANHO_MAXIMO_MENSAGEM_LOG = 500;

    private final IFonteMeteorologica fonteMeteorologica;
    private final ILeituraMeteorologicaDAO leituraMeteorologicaDAO;
    private final EstacoesMonitoradas estacoes;
    private final ILogColetaDAO logColetaDAO;
    private final ConversorLeituraMeteorologica conversorLeitura;
    private final ZoneId fusoHorario;
    private final AgendaPorEstacao agenda;
    private final Map<Long, LocalDateTime> ultimaDataHoraFonte = new ConcurrentHashMap<>();

    public ColetaMeteorologicaService(IFonteMeteorologica fonteMeteorologica,
                                      ILeituraMeteorologicaDAO leituraMeteorologicaDAO,
                                      EstacoesMonitoradas estacoes,
                                      ILogColetaDAO logColetaDAO,
                                      ConversorLeituraMeteorologica conversorLeitura,
                                      @Value("${openmeteo.timezone}") String fusoHorario,
                                      @Value("${coleta.intervalo-ms:10000}") long intervaloMs) {
        this.fonteMeteorologica = fonteMeteorologica;
        this.leituraMeteorologicaDAO = leituraMeteorologicaDAO;
        this.estacoes = estacoes;
        this.logColetaDAO = logColetaDAO;
        this.conversorLeitura = conversorLeitura;
        this.fusoHorario = ZoneId.of(fusoHorario);
        this.agenda = new AgendaPorEstacao(Duration.ofMillis(intervaloMs));
    }

    /**
     * Coleta uma estação por vez: a que estiver com o prazo vencido há mais tempo. A lista é relida a cada
     * verificação, então uma cidade recém-aberta não espera a fila das outras.
     */
    @Scheduled(fixedDelayString = "${coleta.verificacao-estacao-ms:1000}")
    public void executarColetaAgendada() {
        try {
            agenda.proxima(estacoes.listar(), Instant.now()).ifPresent(this::coletar);
        } catch (RuntimeException erro) {
            LOG.warn("Verificação das estações em uso ignorada: {}", erro.getMessage());
        }
    }

    private void coletar(Estacao estacao) {
        long inicioColeta = System.nanoTime();
        try {
            LeituraMeteorologica leitura = coletarESalvarLeitura(estacao);
            agenda.concluir(estacao.getId(), Instant.now());
            registrarColetaComSucesso(estacao, leitura, calcularDuracaoEmMilissegundos(inicioColeta));
            LOG.info("Leitura #{} de {} salva [{}]", leitura.getId(), estacao.getCidade(), leitura.getModoOperacao());
        } catch (FonteMeteorologicaException erro) {
            registrarFalhaNaColeta(estacao, erro, erro.getTipoErro(), erro.getCodigoHttp(),
                    calcularDuracaoEmMilissegundos(inicioColeta));
            LOG.warn("Coleta de {} ignorada: {}", estacao.getCidade(), erro.getMessage());
        } catch (PersistenciaException erro) {
            registrarFalhaNaColeta(estacao, erro, TipoErroColeta.BANCO, null,
                    calcularDuracaoEmMilissegundos(inicioColeta));
            LOG.error("Coleta de {} ignorada: {}", estacao.getCidade(), erro.getMessage());
        } catch (RuntimeException erro) {
            registrarFalhaNaColeta(estacao, erro, TipoErroColeta.OUTRO, null,
                    calcularDuracaoEmMilissegundos(inicioColeta));
            LOG.error("Coleta de {} ignorada", estacao.getCidade(), erro);
        }
    }

    public LeituraMeteorologica coletarESalvarLeitura(Estacao estacao) {
        DadosMeteorologicosAtuais dadosAtuais = fonteMeteorologica.obterDadosAtuais(
                estacao.getLatitude(), estacao.getLongitude(), estacao.getFusoHorario());
        LeituraMeteorologica leitura = conversorLeitura.converterParaLeitura(
                dadosAtuais, DataHoraUtil.agora(fusoHorario));
        leitura.setEstacaoId(estacao.getId());
        leitura.setModoOperacao(fonteMeteorologica.obterModoOperacao());
        leitura.setFonteDados(fonteMeteorologica.obterNomeFonte());
        leitura.setDadoRepetido(leitura.getDataHoraFonte() != null
                && leitura.getDataHoraFonte().equals(ultimaDataHoraFonte.get(estacao.getId())));

        LeituraMeteorologica leituraSalva = leituraMeteorologicaDAO.salvar(leitura);
        if (leituraSalva.getDataHoraFonte() != null) ultimaDataHoraFonte.put(estacao.getId(), leituraSalva.getDataHoraFonte());
        return leituraSalva;
    }

    private void registrarColetaComSucesso(Estacao estacao, LeituraMeteorologica leitura, int duracaoMilissegundos) {
        try {
            LogColeta logColeta = criarLogColeta(estacao, StatusColeta.SUCESSO, duracaoMilissegundos);
            logColeta.setLeituraId(leitura.getId());
            logColetaDAO.salvar(logColeta);
        } catch (RuntimeException erro) {
            LOG.warn("Não foi possível registrar o log da coleta: {}", erro.getMessage());
        }
    }

    private void registrarFalhaNaColeta(Estacao estacao, RuntimeException erro, TipoErroColeta tipoErro,
                                        Integer codigoHttp, int duracaoMilissegundos) {
        agenda.adiar(estacao.getId(), Instant.now());
        try {
            LogColeta logColeta = criarLogColeta(estacao, StatusColeta.ERRO, duracaoMilissegundos);
            logColeta.setTipoErro(tipoErro);
            logColeta.setHttpStatus(codigoHttp);
            logColeta.setMensagem(resumirMensagem(erro.getMessage()));
            logColetaDAO.salvar(logColeta);
        } catch (RuntimeException falhaAoRegistrarLog) {
            LOG.warn("Não foi possível registrar o log da coleta: {}", falhaAoRegistrarLog.getMessage());
        }
    }

    private LogColeta criarLogColeta(Estacao estacao, StatusColeta status, int duracaoMilissegundos) {
        LogColeta logColeta = new LogColeta();
        logColeta.setEstacaoId(estacao.getId());
        logColeta.setDataHora(DataHoraUtil.agora(fusoHorario));
        logColeta.setModoOperacao(fonteMeteorologica.obterModoOperacao());
        logColeta.setStatus(status);
        logColeta.setDuracaoMs(duracaoMilissegundos);
        return logColeta;
    }

    private static int calcularDuracaoEmMilissegundos(long inicioEmNanossegundos) {
        return (int) ((System.nanoTime() - inicioEmNanossegundos) / 1_000_000);
    }

    private static String resumirMensagem(String mensagem) {
        if (mensagem == null) {
            return null;
        }
        return mensagem.length() <= TAMANHO_MAXIMO_MENSAGEM_LOG
                ? mensagem
                : mensagem.substring(0, TAMANHO_MAXIMO_MENSAGEM_LOG);
    }
}
