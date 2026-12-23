package br.com.aps.meteorologia.dao.impl;

import br.com.aps.meteorologia.dao.IAlertaDAO;
import br.com.aps.meteorologia.model.AlertaEnviado;
import br.com.aps.meteorologia.model.Estacao;
import br.com.aps.meteorologia.model.InscricaoAlerta;
import br.com.aps.meteorologia.model.TipoAlerta;
import org.hibernate.Session;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

/** Persistência dos alertas implementada com Hibernate. */
public class AlertaDAOHibernate implements IAlertaDAO {

    @Override
    public boolean salvarInscricao(InscricaoAlerta pedido, Limites limites) {
        String hash = calcularHash(pedido.getEndpoint());
        // atômico: a busca, a conferência das vagas e a gravação valem juntas
        return OperacaoHibernate.executarTransacao("Erro ao salvar a inscrição de alerta", sessao -> {
            InscricaoAlerta atual = sessao.createQuery("from InscricaoAlerta i where i.endpointHash = :hash", InscricaoAlerta.class)
                    .setParameter("hash", hash).uniqueResult();
            boolean mudouDeCidade = atual == null || !atual.getEstacaoId().equals(pedido.getEstacaoId());
            if (atual == null && contar(sessao, "select count(i) from InscricaoAlerta i") >= limites.inscricoes()) return false;
            if (mudouDeCidade && !cabeNaCidade(sessao, pedido.getEstacaoId(), limites.cidades())) return false;

            InscricaoAlerta inscricao = atual == null ? new InscricaoAlerta() : atual;
            inscricao.setEstacaoId(pedido.getEstacaoId());
            inscricao.setEndpoint(pedido.getEndpoint());
            inscricao.setEndpointHash(hash);
            inscricao.setChaveP256dh(pedido.getChaveP256dh());
            inscricao.setChaveAuth(pedido.getChaveAuth());
            inscricao.setTipos(pedido.getTipos());
            inscricao.setAtualizadaEm(pedido.getAtualizadaEm());
            if (atual == null) {
                inscricao.setCriadaEm(pedido.getAtualizadaEm());
                sessao.persist(inscricao);
            }
            return true;
        });
    }

    @Override
    public void removerInscricao(String endpoint) {
        OperacaoHibernate.executarTransacao("Erro ao remover a inscrição de alerta", sessao ->
                sessao.createMutationQuery("delete from InscricaoAlerta i where i.endpointHash = :hash")
                        .setParameter("hash", calcularHash(endpoint)).executeUpdate());
    }

    @Override
    public List<Estacao> buscarEstacoesComInscricao() {
        return OperacaoHibernate.consultar("Erro ao buscar as cidades com alerta", sessao -> sessao.createQuery(
                "from Estacao e where exists (select 1 from InscricaoAlerta i where i.estacaoId = e.id) order by e.id",
                Estacao.class).getResultList());
    }

    @Override
    public List<InscricaoAlerta> buscarInscricoes(Long estacaoId) {
        return OperacaoHibernate.consultar("Erro ao buscar as inscrições de alerta", sessao -> sessao.createQuery(
                        "from InscricaoAlerta i where i.estacaoId = :estacao order by i.id", InscricaoAlerta.class)
                .setParameter("estacao", estacaoId).getResultList());
    }

    @Override
    public boolean reservarEnvio(Long estacaoId, TipoAlerta tipo, Instant agora, Instant repetirSeAntesDe) {
        return OperacaoHibernate.executarTransacao("Erro ao reservar o envio do alerta", sessao -> {
            int renovados = sessao.createMutationQuery("""
                            update AlertaEnviado a set a.enviadoEm = :agora
                            where a.estacaoId = :estacao and a.tipo = :tipo and a.enviadoEm <= :limite""")
                    .setParameter("agora", agora).setParameter("estacao", estacaoId)
                    .setParameter("tipo", tipo).setParameter("limite", repetirSeAntesDe).executeUpdate();
            if (renovados > 0) return true;
            long existentes = sessao.createQuery(
                            "select count(a) from AlertaEnviado a where a.estacaoId = :estacao and a.tipo = :tipo", Long.class)
                    .setParameter("estacao", estacaoId).setParameter("tipo", tipo).getSingleResult();
            if (existentes > 0) return false;
            sessao.persist(new AlertaEnviado(estacaoId, tipo, agora));
            return true;
        });
    }

    @Override
    public boolean pedirTeste(String endpoint, Instant agora) {
        return OperacaoHibernate.executarTransacao("Erro ao pedir o aviso de teste", sessao -> sessao.createMutationQuery(
                        "update InscricaoAlerta i set i.testePedidoEm = :agora where i.endpointHash = :hash")
                .setParameter("agora", agora).setParameter("hash", calcularHash(endpoint)).executeUpdate() > 0);
    }

    @Override
    public List<InscricaoAlerta> retirarTestesPendentes(Instant validoDesde) {
        // atômico: o pedido sai da fila antes do envio, então uma falha no meio não repete o aviso
        return OperacaoHibernate.executarTransacao("Erro ao buscar os avisos de teste", sessao -> {
            List<InscricaoAlerta> pendentes = sessao.createQuery(
                    "from InscricaoAlerta i where i.testePedidoEm is not null order by i.testePedidoEm", InscricaoAlerta.class).getResultList();
            List<InscricaoAlerta> validos = pendentes.stream().filter(i -> !i.getTestePedidoEm().isBefore(validoDesde)).toList();
            pendentes.forEach(inscricao -> inscricao.setTestePedidoEm(null));
            return validos;
        });
    }

    private static boolean cabeNaCidade(Session sessao, Long estacaoId, int limiteDeCidades) {
        long naCidade = sessao.createQuery("select count(i) from InscricaoAlerta i where i.estacaoId = :estacao", Long.class)
                .setParameter("estacao", estacaoId).getSingleResult();
        return naCidade > 0 || contar(sessao, "select count(distinct i.estacaoId) from InscricaoAlerta i") < limiteDeCidades;
    }

    private static long contar(Session sessao, String consulta) {
        return sessao.createQuery(consulta, Long.class).getSingleResult();
    }

    private static String calcularHash(String endpoint) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(endpoint.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível nesta JVM", erro);
        }
    }
}
