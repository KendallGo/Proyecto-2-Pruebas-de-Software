package cr.ac.utn.helpdesk.repository;

import cr.ac.utn.helpdesk.model.Role;
import cr.ac.utn.helpdesk.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    boolean existsByIdentificacion(String identificacion);
    List<User> findByRole(Role role);
    List<User> findByRoleNameAndActiveTrue(String roleName);
    List<User> findAllByOrderByIdAsc();
    long countByRole(Role role);
    long countByRoleNameAndActiveTrue(String roleName);
}
