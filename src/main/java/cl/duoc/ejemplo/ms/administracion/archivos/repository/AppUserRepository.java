package cl.duoc.ejemplo.ms.administracion.archivos.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.duoc.ejemplo.ms.administracion.archivos.entity.AppUser;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

	Optional<AppUser> findByEmail(String email);

	Optional<AppUser> findByUserId(String userId);
}
