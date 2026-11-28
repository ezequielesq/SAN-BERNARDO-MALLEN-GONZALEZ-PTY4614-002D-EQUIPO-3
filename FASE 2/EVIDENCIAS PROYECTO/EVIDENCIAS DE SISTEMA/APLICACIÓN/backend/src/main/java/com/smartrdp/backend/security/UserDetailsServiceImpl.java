package com.smartrdp.backend.security;

import com.smartrdp.backend.usuario.Usuario;
import com.smartrdp.backend.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var usuario = usuarioRepository.findByEmailAndActivoTrue(email)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + email));
        return aPrincipal(usuario);
    }

    /** Resuelve la sesión por el id que lleva el token, no por el correo. */
    public UsuarioAutenticado cargarPorId(Long id) throws UsernameNotFoundException {
        var usuario = usuarioRepository.findByIdAndActivoTrue(id)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + id));
        return aPrincipal(usuario);
    }

    private static UsuarioAutenticado aPrincipal(Usuario usuario) {
        return new UsuarioAutenticado(
                usuario.getId(),
                usuario.getVersionSesion(),
                usuario.getEmail(),
                usuario.getPassword(),
                List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getRol().getCodigo())));
    }
}
