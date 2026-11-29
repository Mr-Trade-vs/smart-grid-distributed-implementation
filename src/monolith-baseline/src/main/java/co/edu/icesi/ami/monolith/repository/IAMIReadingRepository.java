package co.edu.icesi.ami.monolith.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import co.edu.icesi.ami.monolith.model.AMIReading;

@Repository 
public interface  IAMIReadingRepository extends JpaRepository<AMIReading, Long> {
    
    List<AMIReading> findByTransformerId(String transformerId);

    @Query(
        """
        SELECT DISTINCT l.meterId 
        FROM AMIReading l 
        WHERE l.transformerId = :transformerId
        """
    )
    List<String> findDistinctMeterIdsByTransformerId(@Param("transformerId") String transformedId);

    Optional<AMIReading> findFirstByMeterIdOrderByIdAsc(String meterId);

    Optional<AMIReading> findFirstByMeterIdOrderByIdDesc(String meterId);

    @Query("SELECT DISTINCT l.transformerId FROM AMIReading l")
    List<String> findDistinctTransformerIds();
}
