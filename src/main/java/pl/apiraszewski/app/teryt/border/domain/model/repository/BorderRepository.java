
package pl.apiraszewski.app.teryt.border.domain.model.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import pl.apiraszewski.app.teryt.border.domain.model.entity.BorderEntity;
import pl.apiraszewski.app.teryt.terc.domain.model.TercCode;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface BorderRepository extends JpaRepository<BorderEntity, UUID> {

    List<BorderEntity> findByTercCodeIn(Set<TercCode> tercCode);

    @Query(value = "SELECT * from border  where terc_code like :tercCode || '%' ", nativeQuery = true)
    List<BorderEntity> findByTercCode(@Param("tercCode") String tercCode);

}
