-- Último envio de cada tipo de alerta em cada cidade. Impede repetição mesmo se o coletor reiniciar.
CREATE TABLE alerta_enviado (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    estacao_id BIGINT      NOT NULL,
    tipo       VARCHAR(20) NOT NULL,
    enviado_em DATETIME(6) NOT NULL COMMENT 'UTC',
    PRIMARY KEY (id),
    CONSTRAINT uq_alerta_enviado_estacao_tipo UNIQUE (estacao_id, tipo),
    CONSTRAINT fk_alerta_enviado_estacao FOREIGN KEY (estacao_id) REFERENCES estacao (id)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;
