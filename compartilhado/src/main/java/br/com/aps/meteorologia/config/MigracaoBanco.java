package br.com.aps.meteorologia.config;

import org.flywaydb.core.Flyway;

/**
 * Aplica as migrations de {@code db/migration} antes de o Hibernate conferir as tabelas.
 *
 * <p>Até a V2 a estrutura vem do {@code database/schema.sql}: um banco que ainda não tem histórico do Flyway
 * é registrado como V2 e recebe só o que veio depois. Site e coletor podem iniciar juntos, pois o Flyway
 * usa uma trava no banco e apenas um deles aplica cada arquivo.
 */
final class MigracaoBanco {

    private static final String VERSAO_DO_SCHEMA_SQL = "2";

    private MigracaoBanco() {
    }

    static void aplicar(String url, String usuario, String senha) {
        if (url == null || !url.startsWith("jdbc:mysql:")) return; // os testes criam as tabelas em um H2 em memória
        Flyway.configure()
                .dataSource(url, usuario, senha)
                .baselineOnMigrate(true)
                .baselineVersion(VERSAO_DO_SCHEMA_SQL)
                .load()
                .migrate();
    }
}
