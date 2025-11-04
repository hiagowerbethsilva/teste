package br.com.MeuXamego.service;

import br.com.MeuXamego.DTO.UsuarioDTO;
import br.com.MeuXamego.DTO.UpdatePerfilDTO;
import br.com.MeuXamego.DTO.UpdatePerfilResponse;
import br.com.MeuXamego.model.*;
import br.com.MeuXamego.repository.EmpresaRepository;
import br.com.MeuXamego.repository.PessoaFisRepository;
import br.com.MeuXamego.repository.RoleRepository;
import br.com.MeuXamego.repository.UsuarioRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final RoleRepository roleRepository;
    private final PessoaFisRepository pessoaFisRepository;
    private final EmpresaRepository empresaRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationService verificationService;

    // ========= RF01.1 CADASTRO =========
    @Transactional
    public Usuario cadastrarUsuario(UsuarioDTO dto) {

        // valida role
        if (isBlank(dto.getRoleNome())) {
            throw new IllegalArgumentException(
                "roleNome é obrigatório (ex.: ROLE_USUARIO / ROLE_ONG / ROLE_PROTETOR)."
            );
        }

        // email único
        if (usuarioRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new IllegalStateException("E-mail já cadastrado.");
        }

        // regras específicas de tipo
        if ("ROLE_ONG".equals(dto.getRoleNome())) {
            if (isBlank(dto.getNomeOng()))
                throw new IllegalArgumentException("Para ONG, 'nomeOng' é obrigatório.");
            if (isBlank(dto.getCnpj()))
                throw new IllegalArgumentException("Para ONG, 'cnpj' é obrigatório.");
            if (empresaRepository.existsByCnpj(dto.getCnpj())) {
                throw new IllegalStateException("CNPJ já cadastrado.");
            }
        }

        if ("ROLE_PROTETOR".equals(dto.getRoleNome())) {
            if (isBlank(dto.getCpf()))
                throw new IllegalArgumentException("Para PROTETOR, 'cpf' é obrigatório.");
            if (dto.getDataNascimento() == null)
                throw new IllegalArgumentException(
                    "Para PROTETOR, 'dataNascimento' é obrigatório (YYYY-MM-DD)."
                );
            if (pessoaFisRepository.existsByCpf(dto.getCpf())) {
                throw new IllegalStateException("CPF já cadastrado.");
            }
        }

        // monta Usuario
        Usuario usuario = new Usuario();
        usuario.setNome(dto.getNome());
        usuario.setEmail(dto.getEmail());
        usuario.setSenhaHash(passwordEncoder.encode(dto.getSenha()));

        usuario.setBairro(dto.getBairro());
        usuario.setEnderecoDetalhes(dto.getEnderecoDetalhes());
        usuario.setSexo(dto.getSexo());
        usuario.setTelefone(dto.getTelefone());

        usuario.setFotoPerfilUrl("/Home/img/default-avatar.png");

        usuario.setAtivo(false); // ainda não confirmou e-mail
        usuario.setTentativasFalhas(0);
        usuario.setBloqueadoAte(null);

        // role
        Role role = roleRepository.findByNome(dto.getRoleNome())
            .orElseThrow(() ->
                new IllegalArgumentException("Role inexistente: " + dto.getRoleNome())
            );
        usuario.setRole(role);

        // salva Usuario (gera id)
        Usuario salvo = usuarioRepository.save(usuario);

        // se ONG -> cria Empresa
        if ("ROLE_ONG".equals(dto.getRoleNome())) {
            Empresa empresa = new Empresa();
            empresa.setUsuario(salvo);
            empresa.setNomeOng(dto.getNomeOng());
            empresa.setCnpj(dto.getCnpj());
            empresa.setBio(null); // opcional
            empresaRepository.save(empresa);
        }

        // se PROTETOR -> cria PessoaFis
        if ("ROLE_PROTETOR".equals(dto.getRoleNome())) {
            PessoaFis pf = new PessoaFis();
            pf.setUsuario(salvo);
            pf.setCpf(dto.getCpf());
            pf.setSexo(dto.getSexo() != null ? dto.getSexo().name() : null);
            pf.setDataNascimento(dto.getDataNascimento());
            pf.setBio(null);
            pessoaFisRepository.save(pf);
        }

        // manda código de verificação do RF01.2
        verificationService.generateAndSendCode(salvo.getId());

        return salvo;
    }

    // ========= RF01.3 ATUALIZAR PERFIL =========
    @Transactional
    public UpdatePerfilResponse atualizarPerfilUsuarioLogado(UpdatePerfilDTO dto) {

        // TODO (futuro): pegar userId do JWT. Por enquanto forçado id 1.
        Usuario usuarioAtual = usuarioRepository.findById(1)
            .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));

        validarCampos(dto);

        boolean emailMudou = dto.getEmail() != null &&
            !dto.getEmail().equalsIgnoreCase(usuarioAtual.getEmail());

        // atualiza dados básicos do Usuario
        usuarioAtual.setNome(dto.getNome());
        usuarioAtual.setTelefone(dto.getTelefone());
        usuarioAtual.setBairro(dto.getBairro());
        usuarioAtual.setEnderecoDetalhes(dto.getEnderecoDetalhes());

        // atualiza BIO dependendo da role
        String roleNome = usuarioAtual.getRole() != null
            ? usuarioAtual.getRole().getNome()
            : null;

        if (dto.getBio() != null && !dto.getBio().isBlank()) {
            if ("ROLE_ONG".equals(roleNome)) {
                Empresa empresa = usuarioAtual.getEmpresa();
                if (empresa == null) {
                    empresa = new Empresa();
                    empresa.setUsuario(usuarioAtual);
                    empresa.setNomeOng("");
                    empresa.setCnpj("");
                }
                empresa.setBio(dto.getBio());
                empresaRepository.save(empresa);

            } else if ("ROLE_PROTETOR".equals(roleNome)) {
                PessoaFis pf = usuarioAtual.getPessoaFis();
                if (pf == null) {
                    pf = new PessoaFis();
                    pf.setUsuario(usuarioAtual);
                    pf.setCpf("");
                    pf.setSexo(usuarioAtual.getSexo() != null
                        ? usuarioAtual.getSexo().name()
                        : null
                    );
                    // dataNascimento pode ficar null aqui
                }
                pf.setBio(dto.getBio());
                pessoaFisRepository.save(pf);
            }
            // ROLE_USUARIO: ignora bio
        }

        if (emailMudou) {
            String emailNovo = dto.getEmail().trim().toLowerCase();

            usuarioAtual.setEmail(emailNovo);
            usuarioAtual.setAtivo(false); // força reverificação

            usuarioRepository.save(usuarioAtual);

            // dispara novo código pro NOVO e-mail
            verificationService.generateAndSendCode(usuarioAtual.getId());

            return UpdatePerfilResponse.builder()
                .mensagem("Perfil atualizado. Verifique o novo e-mail para confirmar.")
                .requerVerificacaoEmail(true)
                .build();

        } else {
            usuarioRepository.save(usuarioAtual);

            return UpdatePerfilResponse.builder()
                .mensagem("Perfil atualizado com sucesso.")
                .requerVerificacaoEmail(false)
                .build();
        }
    }

    // ========= helpers internos =========

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private void validarCampos(UpdatePerfilDTO dto) {
        if (isBlank(dto.getNome())) {
            throw new IllegalArgumentException("Nome é obrigatório.");
        }
        if (isBlank(dto.getEmail()) ||
            !dto.getEmail().matches("^[^@]+@[^@]+\\.[^@]+$")) {
            throw new IllegalArgumentException("E-mail inválido.");
        }
        if (!isBlank(dto.getTelefone()) &&
            !dto.getTelefone().matches("^\\d{10,11}$")) {
            throw new IllegalArgumentException("Telefone em formato inválido.");
        }
        if (dto.getBairro() == null) {
            throw new IllegalArgumentException("Bairro é obrigatório.");
        }
    }
}

