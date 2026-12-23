-- Aparelhos que pediram alertas do tempo. O endereço de envio identifica o navegador, por isso é dado pessoal:
-- a linha é apagada quando a pessoa desliga os alertas ou quando o serviço de envio avisa que o endereço venceu.
CREATE TABLE inscricao_alerta (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    estacao_id    BIGINT        NOT NULL,
    endpoint      VARCHAR(1024) NOT NULL,
    endpoint_hash CHAR(64)      NOT NULL COMMENT 'SHA-256 do endpoint, que é longo demais para um índice único',
    chave_p256dh  VARCHAR(100)  NOT NULL,
    chave_auth    VARCHAR(30)   NOT NULL,
    tipos         VARCHAR(100)  NOT NULL COMMENT 'Tipos de alerta separados por vírgula',
    criada_em     DATETIME(6)   NOT NULL COMMENT 'UTC',
    atualizada_em DATETIME(6)   NOT NULL COMMENT 'UTC',
    PRIMARY KEY (id),
    CONSTRAINT uq_inscricao_alerta_endpoint UNIQUE (endpoint_hash),
    CONSTRAINT fk_inscricao_alerta_estacao FOREIGN KEY (estacao_id) REFERENCES estacao (id)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    INDEX idx_inscricao_alerta_estacao (estacao_id)
) ENGINE=InnoDB;
