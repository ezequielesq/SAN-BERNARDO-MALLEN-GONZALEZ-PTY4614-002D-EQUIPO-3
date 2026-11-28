package com.smartrdp.backend.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;

/** El usuario de la sesión: además del correo actual lleva su id, que es lo que identifica al token. */
public class UsuarioAutenticado extends User {

    private final Long id;

    public UsuarioAutenticado(Long id, String email, String password, Collection<? extends GrantedAuthority> authorities) {
        super(email, password, authorities);
        this.id = id;
    }

    public Long getId() {
        return id;
    }
}
