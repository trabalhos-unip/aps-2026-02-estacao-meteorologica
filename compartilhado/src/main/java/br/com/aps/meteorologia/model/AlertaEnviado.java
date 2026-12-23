package br.com.aps.meteorologia.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** Último envio de um tipo de alerta em uma cidade. */
@Entity
@Table(name = "alerta_enviado", uniqueConstraints = @UniqueConstraint(columnNames = {"estacao_id", "tipo"}))
public class AlertaEnviado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "estacao_id", nullable = false)
    private Long estacaoId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoAlerta tipo;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;

    protected AlertaEnviado() {
    }

    public AlertaEnviado(Long estacaoId, TipoAlerta tipo, Instant enviadoEm) {
        this.estacaoId = estacaoId;
        this.tipo = tipo;
        this.enviadoEm = enviadoEm;
    }

    public Instant getEnviadoEm() { return enviadoEm; }
}
