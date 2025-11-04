package br.com.MeuXamego.DTO;

import br.com.MeuXamego.model.Bairro;
import br.com.MeuXamego.model.Sexo;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class PerfilResponseDTO {
    private Integer id;
    private String nome;
    private String email;
    private String telefone;
    private String fotoPerfilUrl;
    private String bio;
    private Bairro bairro;
    private String enderecoDetalhes;
    private Sexo sexo;
    private String role;
    private boolean emailVerificado;
}
