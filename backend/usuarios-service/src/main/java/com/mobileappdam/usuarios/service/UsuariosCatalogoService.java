package com.mobileappdam.usuarios.service;

import com.mobileappdam.backend.seguridad.Rol;
import com.mobileappdam.usuarios.dto.ServicioCatalogoResponse;
import com.mobileappdam.usuarios.dto.UsuarioResponse;
import com.mobileappdam.usuarios.repository.CatalogoRepository;
import com.mobileappdam.usuarios.repository.UsuarioRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UsuariosCatalogoService {
    private final UsuarioRepository usuarios;
    private final CatalogoRepository catalogo;

    public UsuariosCatalogoService(UsuarioRepository usuarios, CatalogoRepository catalogo) {
        this.usuarios = usuarios;
        this.catalogo = catalogo;
    }

    public List<UsuarioResponse> listarUsuarios(Rol rol) {
        var resultados = rol == null
                ? usuarios.findAllByOrderByNombreAsc()
                : usuarios.findByRolOrderByNombreAsc(rol);
        return resultados.stream().map(UsuarioResponse::desde).toList();
    }

    public UsuarioResponse consultarUsuario(String id) {
        return usuarios.findById(id).map(UsuarioResponse::desde)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));
    }

    public List<ServicioCatalogoResponse> listarServicios(String categoria) {
        var resultados = categoria == null || categoria.isBlank()
                ? catalogo.findByActivoTrueOrderByNombreAsc()
                : catalogo.findByActivoTrueAndCategoriaIgnoreCaseOrderByNombreAsc(categoria.strip());
        return resultados.stream().map(ServicioCatalogoResponse::desde).toList();
    }

    public ServicioCatalogoResponse consultarServicio(String id) {
        return catalogo.findByIdAndActivoTrue(id).map(ServicioCatalogoResponse::desde)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Servicio no encontrado."));
    }
}
