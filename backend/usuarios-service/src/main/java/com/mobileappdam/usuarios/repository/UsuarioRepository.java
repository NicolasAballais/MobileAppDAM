package com.mobileappdam.usuarios.repository;

import com.mobileappdam.usuarios.document.Rol;
import com.mobileappdam.usuarios.document.Usuario;
import java.util.List;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface UsuarioRepository extends MongoRepository<Usuario, String> {
    List<Usuario> findAllByOrderByNombreAsc();
    List<Usuario> findByRolOrderByNombreAsc(Rol rol);
}
