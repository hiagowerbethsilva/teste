package br.com.MeuXamego.DTO;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class UpdatePerfilResponse {
    private String mensagem;               // ex.: "Perfil atualizado. Verifique o novo e-mail para confirmar."
    private boolean requerVerificacaoEmail; // true se o e-mail mudou e precisa confirmar
}
