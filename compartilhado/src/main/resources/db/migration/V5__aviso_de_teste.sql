-- Pedido de aviso de teste feito em Ajustes. O site grava a hora e o coletor, que tem a chave de envio, apaga ao enviar.
-- Aceita nulo e não exige preencher as linhas atuais.
ALTER TABLE inscricao_alerta
    ADD COLUMN teste_pedido_em DATETIME(6) NULL COMMENT 'UTC; nulo quando não há teste pendente',
    ADD INDEX idx_inscricao_alerta_teste (teste_pedido_em);
