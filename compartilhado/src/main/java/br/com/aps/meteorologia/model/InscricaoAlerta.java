package br.com.aps.meteorologia.model;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Set;

/** Um aparelho que pediu alertas de uma cidade. */
@Entity
@Table(name = "inscricao_alerta")
public class InscricaoAlerta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estacao_id", nullable = false)
    private Long estacaoId;

    @Column(name = "endpoint", nullable = false, length = 1024)
    private String endpoint;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "endpoint_hash", nullable = false, unique = true, length = 64)
    private String endpointHash;

    @Column(name = "chave_p256dh", nullable = false, length = 100)
    private String chaveP256dh;

    @Column(name = "chave_auth", nullable = false, length = 30)
    private String chaveAuth;

    @Convert(converter = TiposAlertaConverter.class)
    @Column(name = "tipos", nullable = false, length = 100)
    private Set<TipoAlerta> tipos;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    @Column(name = "atualizada_em", nullable = false)
    private Instant atualizadaEm;

    /** Nulo quando não há aviso de teste pendente. */
    @Column(name = "teste_pedido_em")
    private Instant testePedidoEm;

    public Long getId() { return id; }
    public Long getEstacaoId() { return estacaoId; }
    public void setEstacaoId(Long estacaoId) { this.estacaoId = estacaoId; }
    public String getEndpoint() { return endpoint; }
    public void setEndpoint(String endpoint) { this.endpoint = endpoint; }
    public String getEndpointHash() { return endpointHash; }
    public void setEndpointHash(String endpointHash) { this.endpointHash = endpointHash; }
    public String getChaveP256dh() { return chaveP256dh; }
    public void setChaveP256dh(String chaveP256dh) { this.chaveP256dh = chaveP256dh; }
    public String getChaveAuth() { return chaveAuth; }
    public void setChaveAuth(String chaveAuth) { this.chaveAuth = chaveAuth; }
    public Set<TipoAlerta> getTipos() { return tipos; }
    public void setTipos(Set<TipoAlerta> tipos) { this.tipos = tipos; }
    public Instant getCriadaEm() { return criadaEm; }
    public void setCriadaEm(Instant criadaEm) { this.criadaEm = criadaEm; }
    public Instant getAtualizadaEm() { return atualizadaEm; }
    public void setAtualizadaEm(Instant atualizadaEm) { this.atualizadaEm = atualizadaEm; }
    public Instant getTestePedidoEm() { return testePedidoEm; }
    public void setTestePedidoEm(Instant testePedidoEm) { this.testePedidoEm = testePedidoEm; }
}
