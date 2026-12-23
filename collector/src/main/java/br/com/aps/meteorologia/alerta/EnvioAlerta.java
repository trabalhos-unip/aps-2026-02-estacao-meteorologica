package br.com.aps.meteorologia.alerta;

import br.com.aps.meteorologia.model.InscricaoAlerta;

/** Entrega de um aviso a um aparelho. */
public interface EnvioAlerta {

    enum Resultado {
        ENTREGUE,
        /** O navegador cancelou a inscrição: o endereço não volta a funcionar. */
        VENCIDA,
        FALHOU
    }

    /** Falso enquanto as chaves de envio não estiverem configuradas. */
    boolean disponivel();

    Resultado enviar(InscricaoAlerta inscricao, MensagemAlerta mensagem, boolean urgente);
}
