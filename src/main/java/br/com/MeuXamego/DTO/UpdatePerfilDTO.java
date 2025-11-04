package br.com.MeuXamego.DTO;

import br.com.MeuXamego.model.Bairro;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdatePerfilDTO {

    private String nome;              // obrigatório
    private String email;             // obrigatório, pode ter mudado
    private String telefone;          // opcional
    private String bio;               // opcional (só ONG / PROTETOR podem editar)

    private Bairro bairro;            // obrigatório (enum)
    private String enderecoDetalhes;  // opcional - complemento, referência, etc.
}
