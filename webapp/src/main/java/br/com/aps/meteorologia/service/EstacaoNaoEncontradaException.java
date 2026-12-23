package br.com.aps.meteorologia.service;

/** A cidade pedida ainda não tem estação cadastrada. */
public class EstacaoNaoEncontradaException extends RuntimeException {
    public EstacaoNaoEncontradaException(String mensagem) {
        super(mensagem);
    }
}
