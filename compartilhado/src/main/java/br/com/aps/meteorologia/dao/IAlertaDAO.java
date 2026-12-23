package br.com.aps.meteorologia.dao;

import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.model.TipoAlerta;

import java.time.Instant;
import java.util.List;

/** Contrato de persistência dos alertas: quem quer receber e o que já foi enviado. */
public interface IAlertaDAO {

    /** Quantos aparelhos e quantas cidades cabem; protegem a VM pequena e a cota da Open-Meteo. */
    record Limites(int inscricoes, int cidades) {}

    /** Cria a inscrição ou, se o aparelho já tiver uma, troca a cidade, as chaves e os tipos. Devolve false se não houver vaga. */
    boolean salvarInscricao(InscricaoAlerta inscricao, Limites limites);

    /** Não faz nada se a inscrição não existir mais. */
    void removerInscricao(String endpoint);

    /** Cidades com pelo menos um aparelho inscrito. */
    List<Estacao> buscarEstacoesComInscricao();

    List<InscricaoAlerta> buscarInscricoes(Long estacaoId);

    /**
     * Reserva o envio de um alerta. Devolve false se o mesmo tipo já saiu para a cidade depois de {@code repetirSeAntesDe}.
     * A reserva é gravada antes do envio: se o coletor cair no meio, é melhor perder um aviso do que repetir todos.
     */
    boolean reservarEnvio(Long estacaoId, TipoAlerta tipo, Instant agora, Instant repetirSeAntesDe);

    /** Deixa um aviso de teste pendente para um aparelho. Devolve false se ele não estiver inscrito. */
    boolean pedirTeste(String endpoint, Instant agora);

    /**
     * Tira da fila todos os testes pendentes e devolve os pedidos a partir de {@code validoDesde}.
     * Os mais antigos são descartados: um teste que chega muito depois do toque só confunde.
     */
    List<InscricaoAlerta> retirarTestesPendentes(Instant validoDesde);
}
