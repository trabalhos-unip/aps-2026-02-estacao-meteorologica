package br.com.aps.meteorologia.alerta;

/** O aparelho não está mais inscrito nos alertas. */
public class InscricaoNaoEncontradaException extends RuntimeException {

    public InscricaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}
