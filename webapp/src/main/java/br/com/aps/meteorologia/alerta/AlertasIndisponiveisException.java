package br.com.aps.meteorologia.alerta;

/** O servidor não pode aceitar inscrições agora: sem chaves de envio ou sem vagas. */
public class AlertasIndisponiveisException extends RuntimeException {

    public AlertasIndisponiveisException(String mensagem) {
        super(mensagem);
    }
}
